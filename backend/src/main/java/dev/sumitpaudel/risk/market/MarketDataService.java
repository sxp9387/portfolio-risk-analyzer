package dev.sumitpaudel.risk.market;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import dev.sumitpaudel.risk.config.RiskProperties;
import dev.sumitpaudel.risk.market.PriceProvider.DataSource;
import dev.sumitpaudel.risk.market.PriceProvider.PricePoint;
import dev.sumitpaudel.risk.market.PriceProvider.PriceSeries;

/**
 * Read-through cache in Postgres in front of the price provider. Alpha Vantage's free
 * tier allows only a few requests per minute and per day, so a symbol is fetched at most
 * once per cache TTL. If a refresh fails, the last cached prices are served instead.
 */
@Service
public class MarketDataService {

    private static final Logger log = LoggerFactory.getLogger(MarketDataService.class);

    private final PriceProvider provider;
    private final JdbcTemplate jdbc;
    private final RiskProperties properties;
    private final Clock clock;

    public MarketDataService(PriceProvider provider, JdbcTemplate jdbc, RiskProperties properties, Clock clock) {
        this.provider = provider;
        this.jdbc = jdbc;
        this.properties = properties;
        this.clock = clock;
    }

    public DataSource activeSource() {
        return provider.source();
    }

    @Transactional
    public PriceSeries weeklyPrices(String symbol) {
        Optional<Refresh> lastRefresh = lastRefresh(symbol);
        boolean fresh = lastRefresh
                .filter(r -> r.source() == provider.source())
                .filter(r -> r.fetchedAt().plus(properties.marketData().cacheTtl()).isAfter(Instant.now(clock)))
                .isPresent();
        if (fresh) {
            return cached(symbol, lastRefresh.get().source());
        }

        try {
            PriceSeries series = provider.fetchWeekly(symbol);
            store(series);
            return series;
        } catch (MarketDataException e) {
            if (e.getReason() != MarketDataException.Reason.UNKNOWN_SYMBOL && lastRefresh.isPresent()) {
                log.warn("Refreshing {} failed ({}); serving cached prices", symbol, e.getReason());
                return cached(symbol, lastRefresh.get().source());
            }
            throw e;
        }
    }

    private void store(PriceSeries series) {
        jdbc.update("DELETE FROM price_history WHERE symbol = ?", series.symbol());
        jdbc.batchUpdate("INSERT INTO price_history (symbol, week_ending, adjusted_close) VALUES (?, ?, ?)",
                series.points(), 500, (ps, point) -> {
                    ps.setString(1, series.symbol());
                    ps.setDate(2, Date.valueOf(point.weekEnding()));
                    ps.setDouble(3, point.adjustedClose());
                });
        jdbc.update("""
                INSERT INTO price_refreshes (symbol, source, fetched_at) VALUES (?, ?, ?)
                ON CONFLICT (symbol) DO UPDATE SET source = EXCLUDED.source, fetched_at = EXCLUDED.fetched_at
                """, series.symbol(), series.source().name(), Timestamp.from(Instant.now(clock)));
    }

    private PriceSeries cached(String symbol, DataSource source) {
        List<PricePoint> points = jdbc.query(
                "SELECT week_ending, adjusted_close FROM price_history WHERE symbol = ? ORDER BY week_ending",
                (rs, i) -> new PricePoint(rs.getDate(1).toLocalDate(), rs.getDouble(2)), symbol);
        return new PriceSeries(symbol, points, source);
    }

    private Optional<Refresh> lastRefresh(String symbol) {
        return jdbc.query("SELECT source, fetched_at FROM price_refreshes WHERE symbol = ?",
                (rs, i) -> new Refresh(DataSource.valueOf(rs.getString(1)), rs.getTimestamp(2).toInstant()), symbol)
                .stream().findFirst();
    }

    private record Refresh(DataSource source, Instant fetchedAt) {
    }
}
