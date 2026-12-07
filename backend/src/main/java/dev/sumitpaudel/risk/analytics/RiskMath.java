package dev.sumitpaudel.risk.analytics;

import java.util.ArrayList;
import java.util.List;

/**
 * Return and risk statistics on periodic (for example weekly) price data.
 * Every method is a pure function of its inputs, so each one is easy to check by hand.
 */
public final class RiskMath {

    private RiskMath() {
    }

    /** Period-over-period simple returns: r_t = P_t / P_{t-1} - 1. */
    public static double[] simpleReturns(double[] prices) {
        if (prices.length < 2) {
            return new double[0];
        }
        double[] returns = new double[prices.length - 1];
        for (int i = 1; i < prices.length; i++) {
            if (prices[i - 1] <= 0) {
                throw new IllegalArgumentException("Prices must be positive");
            }
            returns[i - 1] = prices[i] / prices[i - 1] - 1;
        }
        return returns;
    }

    /**
     * Returns of a portfolio rebalanced to fixed weights every period:
     * r_p,t = sum_i(w_i * r_i,t). Each row of {@code assetReturns} is one asset.
     */
    public static double[] portfolioReturns(double[] weights, double[][] assetReturns) {
        if (weights.length != assetReturns.length) {
            throw new IllegalArgumentException("One weight per asset is required");
        }
        if (weights.length == 0) {
            return new double[0];
        }
        int periods = assetReturns[0].length;
        double[] result = new double[periods];
        for (int asset = 0; asset < weights.length; asset++) {
            if (assetReturns[asset].length != periods) {
                throw new IllegalArgumentException("All return series must have the same length");
            }
            for (int t = 0; t < periods; t++) {
                result[t] += weights[asset] * assetReturns[asset][t];
            }
        }
        return result;
    }

    public static double mean(double[] values) {
        if (values.length == 0) {
            return 0;
        }
        double sum = 0;
        for (double value : values) {
            sum += value;
        }
        return sum / values.length;
    }

    /** Sample standard deviation (n - 1 denominator). */
    public static double sampleStdDev(double[] values) {
        if (values.length < 2) {
            return 0;
        }
        double mean = mean(values);
        double squared = 0;
        for (double value : values) {
            squared += (value - mean) * (value - mean);
        }
        return Math.sqrt(squared / (values.length - 1));
    }

    /** Compound annual growth rate implied by a return series: (prod(1 + r))^(periodsPerYear / n) - 1. */
    public static double annualizedReturn(double[] returns, int periodsPerYear) {
        if (returns.length == 0) {
            return 0;
        }
        double logGrowth = 0;
        for (double r : returns) {
            logGrowth += Math.log1p(r);
        }
        return Math.expm1(logGrowth * periodsPerYear / returns.length);
    }

    /** Volatility scales with the square root of time under independent returns. */
    public static double annualizedVolatility(double[] returns, int periodsPerYear) {
        return sampleStdDev(returns) * Math.sqrt(periodsPerYear);
    }

    /** Excess return earned per unit of total risk. Undefined (NaN) for a riskless series. */
    public static double sharpeRatio(double annualizedReturn, double annualizedVolatility, double riskFreeRate) {
        if (annualizedVolatility == 0) {
            return Double.NaN;
        }
        return (annualizedReturn - riskFreeRate) / annualizedVolatility;
    }

    /** Largest peak-to-trough fall of the cumulative value, as a negative fraction (or 0). */
    public static double maxDrawdown(double[] returns) {
        double value = 1;
        double peak = 1;
        double worst = 0;
        for (double r : returns) {
            value *= 1 + r;
            peak = Math.max(peak, value);
            worst = Math.min(worst, value / peak - 1);
        }
        return worst;
    }

    /** Value of {@code start} invested at the beginning, after each period's return. */
    public static List<Double> growthOf(double start, double[] returns) {
        List<Double> path = new ArrayList<>(returns.length + 1);
        double value = start;
        path.add(value);
        for (double r : returns) {
            value *= 1 + r;
            path.add(value);
        }
        return path;
    }

    /** Pearson correlation. Returns NaN when either series is constant. */
    public static double correlation(double[] a, double[] b) {
        if (a.length != b.length || a.length < 2) {
            throw new IllegalArgumentException("Series must have equal length of at least 2");
        }
        double meanA = mean(a);
        double meanB = mean(b);
        double covariance = 0;
        double varianceA = 0;
        double varianceB = 0;
        for (int i = 0; i < a.length; i++) {
            double da = a[i] - meanA;
            double db = b[i] - meanB;
            covariance += da * db;
            varianceA += da * da;
            varianceB += db * db;
        }
        if (varianceA == 0 || varianceB == 0) {
            return Double.NaN;
        }
        return covariance / Math.sqrt(varianceA * varianceB);
    }
}
