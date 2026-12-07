package dev.sumitpaudel.risk.analysis;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import dev.sumitpaudel.risk.analysis.AnalysisDtos.Correlations;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.GrowthPoint;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.HoldingAnalysis;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.Metrics;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.PortfolioAnalysis;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.Projection;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.ProjectionRequest;
import dev.sumitpaudel.risk.analytics.MonteCarloSimulator;
import dev.sumitpaudel.risk.analytics.RiskMath;
import dev.sumitpaudel.risk.config.RiskProperties;
import dev.sumitpaudel.risk.market.MarketDataService;
import dev.sumitpaudel.risk.market.PriceProvider.DataSource;
import dev.sumitpaudel.risk.market.PriceProvider.PricePoint;
import dev.sumitpaudel.risk.market.PriceProvider.PriceSeries;
import dev.sumitpaudel.risk.portfolio.Holding;
import dev.sumitpaudel.risk.portfolio.Portfolio;
import dev.sumitpaudel.risk.portfolio.PortfolioService;
import dev.sumitpaudel.risk.web.ApiException;

@Service
public class AnalysisService {

    static final int WEEKS_PER_YEAR = 52;
    /** Half a year of weekly data is the least that gives meaningful volatility. */
    static final int MIN_RETURNS = 26;
    private static final double GROWTH_START = 10_000;
    private static final int DEFAULT_PATHS = 5_000;
    private static final long DEFAULT_SEED = 42;

    private final PortfolioService portfolios;
    private final MarketDataService marketData;
    private final RiskProperties properties;

    public AnalysisService(PortfolioService portfolios, MarketDataService marketData, RiskProperties properties) {
        this.portfolios = portfolios;
        this.marketData = marketData;
        this.properties = properties;
    }

    public PortfolioAnalysis analyze(UUID portfolioId, int lookbackYears) {
        Portfolio portfolio = portfolios.get(portfolioId);
        List<Holding> holdings = portfolio.getHoldings();
        if (holdings.isEmpty()) {
            throw ApiException.unprocessable("no_holdings", "Add at least one holding to analyze this portfolio");
        }

        Map<String, PriceSeries> seriesBySymbol = new LinkedHashMap<>();
        for (Holding holding : holdings) {
            seriesBySymbol.put(holding.getSymbol(), marketData.weeklyPrices(holding.getSymbol()));
        }
        AlignedPrices aligned = align(seriesBySymbol, lookbackYears * WEEKS_PER_YEAR + 1);
        int assets = holdings.size();

        double[] marketValues = new double[assets];
        double totalValue = 0;
        for (int i = 0; i < assets; i++) {
            double[] prices = aligned.prices()[i];
            marketValues[i] = holdings.get(i).getShares().doubleValue() * prices[prices.length - 1];
            totalValue += marketValues[i];
        }

        double[] weights = new double[assets];
        double[][] assetReturns = new double[assets][];
        List<HoldingAnalysis> holdingResults = new ArrayList<>();
        for (int i = 0; i < assets; i++) {
            weights[i] = marketValues[i] / totalValue;
            assetReturns[i] = RiskMath.simpleReturns(aligned.prices()[i]);
            double[] prices = aligned.prices()[i];
            holdingResults.add(new HoldingAnalysis(
                    holdings.get(i).getSymbol(),
                    holdings.get(i).getShares().doubleValue(),
                    prices[prices.length - 1],
                    marketValues[i],
                    weights[i],
                    RiskMath.annualizedReturn(assetReturns[i], WEEKS_PER_YEAR),
                    RiskMath.annualizedVolatility(assetReturns[i], WEEKS_PER_YEAR)));
        }

        double[] portfolioReturns = RiskMath.portfolioReturns(weights, assetReturns);
        double annualizedReturn = RiskMath.annualizedReturn(portfolioReturns, WEEKS_PER_YEAR);
        double annualizedVolatility = RiskMath.annualizedVolatility(portfolioReturns, WEEKS_PER_YEAR);
        Metrics metrics = new Metrics(
                annualizedReturn,
                annualizedVolatility,
                nullIfNaN(RiskMath.sharpeRatio(annualizedReturn, annualizedVolatility, properties.riskFreeRate())),
                RiskMath.maxDrawdown(portfolioReturns),
                properties.riskFreeRate(),
                RiskMath.mean(portfolioReturns) * WEEKS_PER_YEAR);

        List<Double> growth = RiskMath.growthOf(GROWTH_START, portfolioReturns);
        List<GrowthPoint> growthPoints = new ArrayList<>(growth.size());
        for (int t = 0; t < growth.size(); t++) {
            growthPoints.add(new GrowthPoint(aligned.dates().get(t), growth.get(t)));
        }

        return new PortfolioAnalysis(portfolioId, combinedSource(seriesBySymbol), aligned.dates().get(aligned.dates().size() - 1),
                aligned.dates().size(), totalValue, metrics, holdingResults, growthPoints,
                correlations(holdings, assetReturns));
    }

    public Projection project(UUID portfolioId, ProjectionRequest request) {
        PortfolioAnalysis analysis = analyze(portfolioId, 5);
        double expectedReturn = request.expectedReturn() != null
                ? request.expectedReturn()
                : analysis.metrics().expectedAnnualReturn();
        double volatility = request.volatility() != null
                ? request.volatility()
                : analysis.metrics().annualizedVolatility();
        int paths = request.paths() != null ? request.paths() : DEFAULT_PATHS;

        MonteCarloSimulator.Result result = MonteCarloSimulator.simulate(new MonteCarloSimulator.Request(
                analysis.totalValue(), request.annualContribution(), request.years(), expectedReturn, volatility,
                paths, request.seed() != null ? request.seed() : DEFAULT_SEED, request.targetValue()));

        return new Projection(analysis.dataSource(), analysis.totalValue(), expectedReturn, volatility, paths,
                result.probabilityOfReachingTarget(), result.bands());
    }

    /**
     * Keeps only the weeks every symbol has a price for, then the most recent
     * {@code maxPoints} of them, so all return series line up date by date.
     */
    static AlignedPrices align(Map<String, PriceSeries> seriesBySymbol, int maxPoints) {
        Set<LocalDate> common = null;
        for (PriceSeries series : seriesBySymbol.values()) {
            Set<LocalDate> dates = series.points().stream().map(PricePoint::weekEnding)
                    .collect(Collectors.toCollection(TreeSet::new));
            if (common == null) {
                common = dates;
            } else {
                common.retainAll(dates);
            }
        }
        List<LocalDate> dates = new ArrayList<>(common == null ? Set.of() : common);
        if (dates.size() > maxPoints) {
            dates = dates.subList(dates.size() - maxPoints, dates.size());
        }
        if (dates.size() < MIN_RETURNS + 1) {
            throw ApiException.unprocessable("insufficient_history",
                    "These holdings share only " + dates.size() + " weeks of price history; at least "
                            + (MIN_RETURNS + 1) + " are needed");
        }

        Set<LocalDate> keep = Set.copyOf(dates);
        double[][] prices = new double[seriesBySymbol.size()][];
        int i = 0;
        for (PriceSeries series : seriesBySymbol.values()) {
            prices[i++] = series.points().stream()
                    .filter(p -> keep.contains(p.weekEnding()))
                    .mapToDouble(PricePoint::adjustedClose)
                    .toArray();
        }
        return new AlignedPrices(dates, prices);
    }

    private static Correlations correlations(List<Holding> holdings, double[][] assetReturns) {
        List<List<Double>> matrix = new ArrayList<>();
        for (double[] a : assetReturns) {
            List<Double> row = new ArrayList<>();
            for (double[] b : assetReturns) {
                row.add(nullIfNaN(RiskMath.correlation(a, b)));
            }
            matrix.add(row);
        }
        return new Correlations(holdings.stream().map(Holding::getSymbol).toList(), matrix);
    }

    private static DataSource combinedSource(Map<String, PriceSeries> seriesBySymbol) {
        return seriesBySymbol.values().stream().anyMatch(s -> s.source() == DataSource.SIMULATED)
                ? DataSource.SIMULATED
                : DataSource.ALPHA_VANTAGE;
    }

    private static Double nullIfNaN(double value) {
        return Double.isNaN(value) ? null : value;
    }

    record AlignedPrices(List<LocalDate> dates, double[][] prices) {
    }
}
