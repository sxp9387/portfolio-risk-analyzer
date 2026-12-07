package dev.sumitpaudel.risk.portfolio;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.sumitpaudel.risk.portfolio.PortfolioDtos.HoldingInput;
import dev.sumitpaudel.risk.web.ApiException;

@Service
public class PortfolioService {

    private final PortfolioRepository portfolios;
    private final Clock clock;

    public PortfolioService(PortfolioRepository portfolios, Clock clock) {
        this.portfolios = portfolios;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Portfolio> list() {
        return portfolios.findAllByOrderByCreatedAt();
    }

    @Transactional
    public Portfolio create(String name) {
        return portfolios.save(new Portfolio(name.strip(), Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public Portfolio get(UUID id) {
        return portfolios.findWithHoldingsById(id).orElseThrow(() -> ApiException.notFound("Portfolio"));
    }

    /** Upper-cases tickers and merges duplicates by adding their shares together. */
    @Transactional
    public Portfolio replaceHoldings(UUID id, List<HoldingInput> inputs) {
        Portfolio portfolio = get(id);
        Map<String, BigDecimal> merged = new LinkedHashMap<>();
        for (HoldingInput input : inputs) {
            merged.merge(input.symbol().strip().toUpperCase(Locale.ROOT), input.shares(), BigDecimal::add);
        }
        // Hibernate flushes inserts before orphan deletes, which would trip the
        // (portfolio_id, symbol) unique constraint when a ticker is kept, so delete first.
        portfolio.clearHoldings();
        portfolios.flush();
        portfolio.addHoldings(merged.entrySet().stream()
                .map(e -> new Holding.Spec(e.getKey(), e.getValue()))
                .toList());
        return portfolios.save(portfolio);
    }

    @Transactional
    public void delete(UUID id) {
        portfolios.delete(get(id));
    }
}
