package dev.sumitpaudel.risk.market;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Generates repeatable fake weekly prices (geometric Brownian motion seeded by the
 * symbol) so the app can be explored without an API key. Every response is tagged
 * {@link DataSource#SIMULATED}, and the UI shows a banner saying so.
 */
public class SimulatedPriceProvider implements PriceProvider {

    private static final int WEEKS = 5 * 52 + 1;

    private final Clock clock;

    public SimulatedPriceProvider(Clock clock) {
        this.clock = clock;
    }

    @Override
    public PriceSeries fetchWeekly(String symbol) {
        SplittableRandom random = new SplittableRandom(symbol.hashCode());
        // Give each symbol its own plausible personality: 2-14% drift, 12-40% volatility.
        double annualDrift = 0.02 + random.nextDouble() * 0.12;
        double annualVolatility = 0.12 + random.nextDouble() * 0.28;
        double weeklyDrift = annualDrift / 52;
        double weeklyVolatility = annualVolatility / Math.sqrt(52);

        LocalDate lastFriday = LocalDate.now(clock).with(TemporalAdjusters.previousOrSame(DayOfWeek.FRIDAY));
        double price = 20 + random.nextDouble() * 280;
        List<PricePoint> points = new ArrayList<>(WEEKS);
        for (int i = WEEKS - 1; i >= 0; i--) {
            points.add(new PricePoint(lastFriday.minusWeeks(i), Math.round(price * 100) / 100.0));
            double shock = Math.sqrt(-2 * Math.log(1 - random.nextDouble())) * Math.cos(2 * Math.PI * random.nextDouble());
            price *= Math.exp(weeklyDrift - weeklyVolatility * weeklyVolatility / 2 + weeklyVolatility * shock);
        }
        return new PriceSeries(symbol, points, DataSource.SIMULATED);
    }

    @Override
    public DataSource source() {
        return DataSource.SIMULATED;
    }
}
