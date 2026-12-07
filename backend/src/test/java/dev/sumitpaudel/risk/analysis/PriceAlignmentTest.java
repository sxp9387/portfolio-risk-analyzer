package dev.sumitpaudel.risk.analysis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.sumitpaudel.risk.analysis.AnalysisService.AlignedPrices;
import dev.sumitpaudel.risk.market.PriceProvider.DataSource;
import dev.sumitpaudel.risk.market.PriceProvider.PricePoint;
import dev.sumitpaudel.risk.market.PriceProvider.PriceSeries;
import dev.sumitpaudel.risk.web.ApiException;

class PriceAlignmentTest {

    private static final LocalDate START = LocalDate.of(2024, 1, 5);

    @Test
    void keepsOnlyWeeksEverySymbolHas() {
        Map<String, PriceSeries> input = new LinkedHashMap<>();
        input.put("OLD", series("OLD", 0, 40, 100));
        input.put("NEW", series("NEW", 10, 40, 50)); // listed ten weeks later

        AlignedPrices aligned = AnalysisService.align(input, 1_000);

        assertThat(aligned.dates()).hasSize(30);
        assertThat(aligned.dates().get(0)).isEqualTo(START.plusWeeks(10));
        assertThat(aligned.prices()[0]).hasSize(30);
        assertThat(aligned.prices()[1]).hasSize(30);
        assertThat(aligned.prices()[0][0]).isEqualTo(110.0);
        assertThat(aligned.prices()[1][0]).isEqualTo(50.0);
    }

    @Test
    void trimsToTheMostRecentLookbackWindow() {
        AlignedPrices aligned = AnalysisService.align(Map.of("A", series("A", 0, 100, 10)), 53);
        assertThat(aligned.dates()).hasSize(53);
        assertThat(aligned.dates().get(52)).isEqualTo(START.plusWeeks(99));
    }

    @Test
    void refusesTooLittleOverlap() {
        Map<String, PriceSeries> input = new LinkedHashMap<>();
        input.put("A", series("A", 0, 30, 10));
        input.put("B", series("B", 20, 30, 10));

        assertThatThrownBy(() -> AnalysisService.align(input, 1_000))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("only 10 weeks");
    }

    /** Weekly points from {@code offset} weeks after START; price = base + weeks since the series began. */
    private static PriceSeries series(String symbol, int offset, int weeks, double base) {
        List<PricePoint> points = new ArrayList<>();
        for (int i = offset; i < weeks; i++) {
            points.add(new PricePoint(START.plusWeeks(i), base + (i - offset)));
        }
        return new PriceSeries(symbol, points, DataSource.SIMULATED);
    }
}
