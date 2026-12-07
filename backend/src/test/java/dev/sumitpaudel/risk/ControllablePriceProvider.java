package dev.sumitpaudel.risk;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

import dev.sumitpaudel.risk.market.MarketDataException;
import dev.sumitpaudel.risk.market.PriceProvider;
import dev.sumitpaudel.risk.market.SimulatedPriceProvider;

/** Simulated prices plus a call counter and a switch to make the next fetch fail. */
public class ControllablePriceProvider implements PriceProvider {

    private final SimulatedPriceProvider delegate;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile MarketDataException nextFailure;

    public ControllablePriceProvider(Clock clock) {
        this.delegate = new SimulatedPriceProvider(clock);
    }

    @Override
    public PriceSeries fetchWeekly(String symbol) {
        calls.incrementAndGet();
        MarketDataException failure = nextFailure;
        if (failure != null) {
            nextFailure = null;
            throw failure;
        }
        if (symbol.startsWith("BAD")) {
            throw new MarketDataException(MarketDataException.Reason.UNKNOWN_SYMBOL, "Unknown symbol: " + symbol);
        }
        return delegate.fetchWeekly(symbol);
    }

    @Override
    public DataSource source() {
        return DataSource.SIMULATED;
    }

    public int calls() {
        return calls.get();
    }

    public void failNextFetch(MarketDataException.Reason reason) {
        nextFailure = new MarketDataException(reason, "Simulated failure: " + reason);
    }
}
