package dev.sumitpaudel.risk.analytics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SplittableRandom;

/**
 * Simulates many possible futures for a portfolio with yearly contributions.
 * <p>
 * Each year's growth factor is drawn from a lognormal distribution whose mean and
 * standard deviation match the requested arithmetic return and volatility. A lognormal
 * keeps the value from ever going below zero, unlike a normal distribution of returns.
 * Contributions are added at the end of each year.
 */
public final class MonteCarloSimulator {

    public static final double[] PERCENTILES = {0.10, 0.25, 0.50, 0.75, 0.90};

    private MonteCarloSimulator() {
    }

    public record Request(double startingValue, double annualContribution, int years, double expectedReturn,
            double volatility, int paths, long seed, double targetValue) {

        public Request {
            if (years < 1 || paths < 1) {
                throw new IllegalArgumentException("years and paths must be positive");
            }
            if (expectedReturn <= -1) {
                throw new IllegalArgumentException("expectedReturn must be greater than -100%");
            }
            if (volatility < 0) {
                throw new IllegalArgumentException("volatility cannot be negative");
            }
        }
    }

    /** Percentile values at the end of each year; index 0 is today. */
    public record YearBand(int year, double p10, double p25, double p50, double p75, double p90) {
    }

    public record Result(List<YearBand> bands, double probabilityOfReachingTarget, double meanEndingValue) {
    }

    public static Result simulate(Request request) {
        SplittableRandom random = new SplittableRandom(request.seed());
        double logSigma = Math.sqrt(Math.log1p(
                Math.pow(request.volatility() / (1 + request.expectedReturn()), 2)));
        double logMu = Math.log1p(request.expectedReturn()) - logSigma * logSigma / 2;

        // values[year][path]
        double[][] values = new double[request.years() + 1][request.paths()];
        Arrays.fill(values[0], request.startingValue());
        for (int path = 0; path < request.paths(); path++) {
            double value = request.startingValue();
            for (int year = 1; year <= request.years(); year++) {
                double growth = Math.exp(logMu + logSigma * nextGaussian(random));
                value = value * growth + request.annualContribution();
                values[year][path] = value;
            }
        }

        List<YearBand> bands = new ArrayList<>(request.years() + 1);
        for (int year = 0; year <= request.years(); year++) {
            double[] sorted = values[year].clone();
            Arrays.sort(sorted);
            bands.add(new YearBand(year,
                    percentile(sorted, PERCENTILES[0]),
                    percentile(sorted, PERCENTILES[1]),
                    percentile(sorted, PERCENTILES[2]),
                    percentile(sorted, PERCENTILES[3]),
                    percentile(sorted, PERCENTILES[4])));
        }

        double[] ending = values[request.years()];
        long hits = Arrays.stream(ending).filter(v -> v >= request.targetValue()).count();
        return new Result(bands, (double) hits / request.paths(), RiskMath.mean(ending));
    }

    /** Linear interpolation between closest ranks on an already sorted array. */
    static double percentile(double[] sorted, double p) {
        if (sorted.length == 1) {
            return sorted[0];
        }
        double rank = p * (sorted.length - 1);
        int lower = (int) Math.floor(rank);
        int upper = (int) Math.ceil(rank);
        return sorted[lower] + (sorted[upper] - sorted[lower]) * (rank - lower);
    }

    /** Box-Muller transform; SplittableRandom has no nextGaussian on Java 17. */
    private static double nextGaussian(SplittableRandom random) {
        double u1 = 1.0 - random.nextDouble();
        double u2 = random.nextDouble();
        return Math.sqrt(-2 * Math.log(u1)) * Math.cos(2 * Math.PI * u2);
    }
}
