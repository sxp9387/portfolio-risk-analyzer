package dev.sumitpaudel.risk.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.sumitpaudel.risk.analytics.MonteCarloSimulator.Request;
import dev.sumitpaudel.risk.analytics.MonteCarloSimulator.Result;
import dev.sumitpaudel.risk.analytics.MonteCarloSimulator.YearBand;

class MonteCarloSimulatorTest {

    @Test
    void withZeroVolatilityEveryPathMatchesTheFutureValueFormula() {
        Result result = MonteCarloSimulator.simulate(new Request(10_000, 1_000, 10, 0.05, 0.0, 50, 1, 0));
        double r = 0.05;
        double expected = 10_000 * Math.pow(1 + r, 10) + 1_000 * (Math.pow(1 + r, 10) - 1) / r;

        YearBand last = result.bands().get(10);
        assertThat(last.p10()).isCloseTo(expected, within(1e-6));
        assertThat(last.p90()).isCloseTo(expected, within(1e-6));
    }

    @Test
    void lognormalDrawsMatchTheRequestedMeanAndVolatility() {
        // One year, no contributions: ending value / start is the simulated growth factor.
        Result result = MonteCarloSimulator.simulate(new Request(1.0, 0, 1, 0.07, 0.15, 200_000, 42, 0));
        assertThat(result.meanEndingValue()).isCloseTo(1.07, within(0.002));
    }

    @Test
    void sameSeedGivesTheSameResult() {
        Request request = new Request(50_000, 5_000, 20, 0.06, 0.18, 2_000, 7, 500_000);
        assertThat(MonteCarloSimulator.simulate(request)).isEqualTo(MonteCarloSimulator.simulate(request));
    }

    @Test
    void percentileBandsAreOrderedAndWidenOverTime() {
        List<YearBand> bands = MonteCarloSimulator.simulate(
                new Request(100_000, 0, 30, 0.07, 0.16, 5_000, 3, 0)).bands();

        assertThat(bands).hasSize(31);
        assertThat(bands.get(0).p10()).isEqualTo(100_000);
        for (YearBand band : bands) {
            assertThat(band.p10()).isLessThanOrEqualTo(band.p25());
            assertThat(band.p25()).isLessThanOrEqualTo(band.p50());
            assertThat(band.p50()).isLessThanOrEqualTo(band.p75());
            assertThat(band.p75()).isLessThanOrEqualTo(band.p90());
        }
        double spreadYear5 = bands.get(5).p90() - bands.get(5).p10();
        double spreadYear30 = bands.get(30).p90() - bands.get(30).p10();
        assertThat(spreadYear30).isGreaterThan(spreadYear5);
    }

    @Test
    void probabilityOfReachingTargetIsBetweenZeroAndOne() {
        Result easy = MonteCarloSimulator.simulate(new Request(100_000, 0, 10, 0.07, 0.15, 2_000, 1, 1));
        Result impossible = MonteCarloSimulator.simulate(new Request(100_000, 0, 10, 0.07, 0.15, 2_000, 1, 1e12));
        Result coinFlip = MonteCarloSimulator.simulate(new Request(100_000, 0, 10, 0.07, 0.15, 5_000, 1,
                MonteCarloSimulator.simulate(new Request(100_000, 0, 10, 0.07, 0.15, 5_000, 1, 0))
                        .bands().get(10).p50()));

        assertThat(easy.probabilityOfReachingTarget()).isEqualTo(1.0);
        assertThat(impossible.probabilityOfReachingTarget()).isZero();
        assertThat(coinFlip.probabilityOfReachingTarget()).isCloseTo(0.5, within(0.01));
    }

    @Test
    void neverProducesNegativeValues() {
        List<YearBand> bands = MonteCarloSimulator.simulate(
                new Request(10_000, 0, 40, 0.02, 0.60, 5_000, 9, 0)).bands();
        assertThat(bands).allSatisfy(band -> assertThat(band.p10()).isPositive());
    }

    @Test
    void percentileInterpolatesBetweenRanks() {
        double[] sorted = {10, 20, 30, 40, 50};
        assertThat(MonteCarloSimulator.percentile(sorted, 0.5)).isEqualTo(30);
        assertThat(MonteCarloSimulator.percentile(sorted, 0.1)).isCloseTo(14, within(1e-9));
        assertThat(MonteCarloSimulator.percentile(new double[] {7}, 0.9)).isEqualTo(7);
    }

    @Test
    void validatesInputs() {
        assertThatThrownBy(() -> new Request(1, 0, 0, 0.05, 0.1, 10, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Request(1, 0, 5, -1.5, 0.1, 10, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Request(1, 0, 5, 0.05, -0.1, 10, 1, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
