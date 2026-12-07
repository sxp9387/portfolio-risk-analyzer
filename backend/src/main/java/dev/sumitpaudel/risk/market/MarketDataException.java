package dev.sumitpaudel.risk.market;

public class MarketDataException extends RuntimeException {

    private final Reason reason;

    public MarketDataException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason getReason() {
        return reason;
    }

    public enum Reason {
        UNKNOWN_SYMBOL,
        RATE_LIMITED,
        UNAVAILABLE
    }
}
