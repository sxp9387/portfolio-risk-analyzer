package dev.sumitpaudel.risk.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class RiskMathTest {

    private static final double EPS = 1e-12;

    @Test
    void simpleReturnsFromPrices() {
        assertThat(RiskMath.simpleReturns(new double[] {100, 110, 99}))
                .containsExactly(new double[] {0.10, -0.10}, within(EPS));
        assertThat(RiskMath.simpleReturns(new double[] {100})).isEmpty();
    }

    @Test
    void rejectsNonPositivePrices() {
        assertThatThrownBy(() -> RiskMath.simpleReturns(new double[] {0, 10}))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void portfolioReturnIsTheWeightedSum() {
        double[][] assets = {{0.10, -0.05}, {0.02, 0.04}};
        assertThat(RiskMath.portfolioReturns(new double[] {0.6, 0.4}, assets))
                .containsExactly(new double[] {0.068, -0.014}, within(EPS));
    }

    @Test
    void portfolioReturnsValidateShapes() {
        assertThatThrownBy(() -> RiskMath.portfolioReturns(new double[] {1}, new double[][] {{0.1}, {0.2}}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RiskMath.portfolioReturns(new double[] {0.5, 0.5},
                new double[][] {{0.1, 0.2}, {0.1}}))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(RiskMath.portfolioReturns(new double[0], new double[0][])).isEmpty();
    }

    @Test
    void sampleStandardDeviationUsesNMinusOne() {
        // Mean 5, squared deviations sum to 32, 32 / 7 -> sqrt = 2.13809...
        assertThat(RiskMath.sampleStdDev(new double[] {2, 4, 4, 4, 5, 5, 7, 9}))
                .isCloseTo(Math.sqrt(32.0 / 7.0), within(EPS));
        assertThat(RiskMath.sampleStdDev(new double[] {3})).isZero();
    }

    @Test
    void annualizedReturnCompoundsGeometrically() {
        // Four quarters of +2% each compound to 8.243216%.
        assertThat(RiskMath.annualizedReturn(new double[] {0.02, 0.02, 0.02, 0.02}, 4))
                .isCloseTo(0.08243216, within(1e-9));
        // A +50% then -50% round trip loses money, which an arithmetic average would hide.
        assertThat(RiskMath.annualizedReturn(new double[] {0.5, -0.5}, 2)).isCloseTo(-0.25, within(EPS));
        assertThat(RiskMath.annualizedReturn(new double[0], 52)).isZero();
    }

    @Test
    void annualizedVolatilityScalesWithSquareRootOfTime() {
        double[] weekly = {0.01, -0.02, 0.015, 0.0, -0.005};
        assertThat(RiskMath.annualizedVolatility(weekly, 52))
                .isCloseTo(RiskMath.sampleStdDev(weekly) * Math.sqrt(52), within(EPS));
    }

    @Test
    void sharpeRatioIsExcessReturnPerUnitOfRisk() {
        assertThat(RiskMath.sharpeRatio(0.10, 0.15, 0.04)).isCloseTo(0.4, within(EPS));
        assertThat(RiskMath.sharpeRatio(0.04, 0.0, 0.04)).isNaN();
    }

    @Test
    void maxDrawdownTracksTheWorstPeakToTroughFall() {
        // 1.0 -> 1.2 (peak) -> 0.9 (-25% from peak) -> 1.08 -> 1.296
        assertThat(RiskMath.maxDrawdown(new double[] {0.2, -0.25, 0.2, 0.2})).isCloseTo(-0.25, within(EPS));
        assertThat(RiskMath.maxDrawdown(new double[] {0.01, 0.02})).isZero();
    }

    @Test
    void growthOfTenThousand() {
        assertThat(RiskMath.growthOf(10_000, new double[] {0.10, -0.10}))
                .usingComparatorForType((x, y) -> Math.abs(x - y) < 1e-9 ? 0 : Double.compare(x, y), Double.class)
                .containsExactly(10_000.0, 11_000.0, 9_900.0);
    }

    @Test
    void correlationOfKnownSeries() {
        double[] a = {1, 2, 3, 4};
        assertThat(RiskMath.correlation(a, new double[] {2, 4, 6, 8})).isCloseTo(1.0, within(EPS));
        assertThat(RiskMath.correlation(a, new double[] {8, 6, 4, 2})).isCloseTo(-1.0, within(EPS));
        assertThat(RiskMath.correlation(a, new double[] {5, 5, 5, 5})).isNaN();
        assertThatThrownBy(() -> RiskMath.correlation(a, new double[] {1, 2}))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
