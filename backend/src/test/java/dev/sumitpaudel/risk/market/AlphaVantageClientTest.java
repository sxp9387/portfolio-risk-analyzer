package dev.sumitpaudel.risk.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import dev.sumitpaudel.risk.market.MarketDataException.Reason;
import dev.sumitpaudel.risk.market.PriceProvider.PriceSeries;
import tools.jackson.databind.json.JsonMapper;

class AlphaVantageClientTest {

    private final RestClient.Builder builder = RestClient.builder().baseUrl("https://av.test");
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final AlphaVantageClient client = new AlphaVantageClient(builder.build(), JsonMapper.builder().build(),
            "test-key");

    @Test
    void parsesARealWeeklyAdjustedResponseOldestFirst() throws IOException {
        server.expect(requestTo(startsWith("https://av.test/query")))
                .andExpect(queryParam("function", "TIME_SERIES_WEEKLY_ADJUSTED"))
                .andExpect(queryParam("symbol", "IBM"))
                .andExpect(queryParam("apikey", "test-key"))
                .andRespond(withSuccess(fixture("alphavantage/ibm-weekly.json"), MediaType.APPLICATION_JSON));

        PriceSeries series = client.fetchWeekly("IBM");

        assertThat(series.source()).isEqualTo(PriceProvider.DataSource.ALPHA_VANTAGE);
        assertThat(series.points()).hasSize(60);
        assertThat(series.points().get(0).weekEnding()).isEqualTo(LocalDate.of(2025, 10, 17));
        assertThat(series.points().get(59).weekEnding()).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(series.points()).isSortedAccordingTo((a, b) -> a.weekEnding().compareTo(b.weekEnding()));
        assertThat(series.points()).allSatisfy(p -> assertThat(p.adjustedClose()).isPositive());
        server.verify();
    }

    @Test
    void usesTheAdjustedCloseNotTheRawClose() {
        PriceSeries series = client.parse("X", """
                {"Weekly Adjusted Time Series": {
                  "2024-01-05": {"4. close": "100.00", "5. adjusted close": "97.50"}
                }}""");
        assertThat(series.points().get(0).adjustedClose()).isEqualTo(97.50);
    }

    @Test
    void reportsUnknownSymbols() {
        assertThatThrownBy(() -> client.parse("NOPE", "{\"Error Message\": \"Invalid API call.\"}"))
                .isInstanceOf(MarketDataException.class)
                .extracting(e -> ((MarketDataException) e).getReason()).isEqualTo(Reason.UNKNOWN_SYMBOL);
    }

    @Test
    void reportsQuotaMessagesAsRateLimited() {
        for (String body : new String[] {"{\"Note\": \"Thank you for using Alpha Vantage!\"}",
                "{\"Information\": \"standard API rate limit is 25 requests per day\"}"}) {
            assertThatThrownBy(() -> client.parse("IBM", body))
                    .extracting(e -> ((MarketDataException) e).getReason()).isEqualTo(Reason.RATE_LIMITED);
        }
    }

    @Test
    void reportsUnexpectedShapesAndServerErrorsAsUnavailable() {
        assertThatThrownBy(() -> client.parse("IBM", "{\"something\": 1}"))
                .extracting(e -> ((MarketDataException) e).getReason()).isEqualTo(Reason.UNAVAILABLE);

        server.expect(requestTo(startsWith("https://av.test/query"))).andRespond(withServerError());
        assertThatThrownBy(() -> client.fetchWeekly("IBM"))
                .extracting(e -> ((MarketDataException) e).getReason()).isEqualTo(Reason.UNAVAILABLE);
    }

    private static String fixture(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }
}
