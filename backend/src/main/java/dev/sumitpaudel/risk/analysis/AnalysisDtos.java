package dev.sumitpaudel.risk.analysis;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import dev.sumitpaudel.risk.analytics.MonteCarloSimulator.YearBand;
import dev.sumitpaudel.risk.market.PriceProvider.DataSource;

public final class AnalysisDtos {

    private AnalysisDtos() {
    }

    /** Ratios are fractions (0.07 = 7%). Values that are undefined, like Sharpe at zero volatility, are null. */
    public record PortfolioAnalysis(
            UUID portfolioId,
            DataSource dataSource,
            LocalDate asOf,
            int weeksOfHistory,
            double totalValue,
            Metrics metrics,
            List<HoldingAnalysis> holdings,
            List<GrowthPoint> growthOfTenThousand,
            Correlations correlations) {
    }

    public record Metrics(
            double annualizedReturn,
            double annualizedVolatility,
            Double sharpeRatio,
            double maxDrawdown,
            double riskFreeRate,
            /** Arithmetic annual mean, the input a Monte Carlo projection expects. */
            double expectedAnnualReturn) {
    }

    public record HoldingAnalysis(String symbol, double shares, double price, double marketValue, double weight,
            double annualizedReturn, double annualizedVolatility) {
    }

    public record GrowthPoint(LocalDate date, double value) {
    }

    public record Correlations(List<String> symbols, List<List<Double>> matrix) {
    }

    public record ProjectionRequest(
            @Min(1) @Max(60) int years,
            @DecimalMin("0") @DecimalMax("10000000") double annualContribution,
            @DecimalMin("0") double targetValue,
            @DecimalMin("-0.5") @DecimalMax("0.5") Double expectedReturn,
            @DecimalMin("0") @DecimalMax("1.0") Double volatility,
            @Min(100) @Max(20000) Integer paths,
            Long seed) {
    }

    public record Projection(
            DataSource dataSource,
            double startingValue,
            double expectedReturn,
            double volatility,
            int paths,
            double probabilityOfReachingTarget,
            List<YearBand> bands) {
    }
}
