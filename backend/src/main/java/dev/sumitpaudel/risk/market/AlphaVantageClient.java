package dev.sumitpaudel.risk.market;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import dev.sumitpaudel.risk.market.MarketDataException.Reason;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Reads TIME_SERIES_WEEKLY_ADJUSTED, which is on Alpha Vantage's free tier and goes back
 * about 20 years. Alpha Vantage reports errors as HTTP 200 with a message field, so the
 * body has to be inspected to tell a bad symbol from a quota problem.
 */
public class AlphaVantageClient implements PriceProvider {

    private static final String SERIES_FIELD = "Weekly Adjusted Time Series";
    private static final String ADJUSTED_CLOSE_FIELD = "5. adjusted close";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;

    public AlphaVantageClient(RestClient restClient, ObjectMapper objectMapper, String apiKey) {
        this.restClient = restClient;
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
    }

    @Override
    public PriceSeries fetchWeekly(String symbol) {
        String body;
        try {
            body = restClient.get()
                    .uri(uri -> uri.path("/query")
                            .queryParam("function", "TIME_SERIES_WEEKLY_ADJUSTED")
                            .queryParam("symbol", symbol)
                            .queryParam("apikey", apiKey)
                            .build())
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw new MarketDataException(Reason.UNAVAILABLE, "Market data provider is unreachable");
        }
        return parse(symbol, body);
    }

    PriceSeries parse(String symbol, String body) {
        JsonNode root = objectMapper.readTree(body == null ? "{}" : body);

        if (root.has("Error Message")) {
            throw new MarketDataException(Reason.UNKNOWN_SYMBOL, "Unknown symbol: " + symbol);
        }
        if (root.has("Note") || root.has("Information")) {
            throw new MarketDataException(Reason.RATE_LIMITED,
                    "Market data quota reached. Try again later or use cached symbols.");
        }
        JsonNode series = root.get(SERIES_FIELD);
        if (series == null || !series.isObject()) {
            throw new MarketDataException(Reason.UNAVAILABLE, "Unexpected response from market data provider");
        }

        List<PricePoint> points = new ArrayList<>();
        for (Map.Entry<String, JsonNode> week : series.properties()) {
            double close = Double.parseDouble(week.getValue().get(ADJUSTED_CLOSE_FIELD).asString());
            if (close > 0) {
                points.add(new PricePoint(LocalDate.parse(week.getKey()), close));
            }
        }
        points.sort(Comparator.comparing(PricePoint::weekEnding));
        return new PriceSeries(symbol, points, DataSource.ALPHA_VANTAGE);
    }

    @Override
    public DataSource source() {
        return DataSource.ALPHA_VANTAGE;
    }
}
