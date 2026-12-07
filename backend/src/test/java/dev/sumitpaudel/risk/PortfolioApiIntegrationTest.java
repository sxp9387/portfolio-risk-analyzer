package dev.sumitpaudel.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import dev.sumitpaudel.risk.market.MarketDataException;

@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, PortfolioApiIntegrationTest.FakeMarket.class})
class PortfolioApiIntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    static class FakeMarket {

        @Bean
        @Primary
        ControllablePriceProvider controllablePriceProvider(Clock clock) {
            return new ControllablePriceProvider(clock);
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ControllablePriceProvider provider;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsAPortfolioAndNormalizesHoldings() throws Exception {
        String id = createPortfolio("Retirement");

        putHoldings(id, """
                [{"symbol":"vti","shares":10},{"symbol":"BND","shares":5},{"symbol":"VTI","shares":2.5}]""")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holdings.length()").value(2))
                .andExpect(jsonPath("$.holdings[?(@.symbol=='VTI')].shares").value(12.5));

        // Replacing holdings that keep the same ticker must not trip the unique constraint.
        putHoldings(id, "[{\"symbol\":\"VTI\",\"shares\":20}]")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.holdings[0].shares").value(20));
    }

    @Test
    void analyzesRiskAndReturn() throws Exception {
        String id = createPortfolio("Growth");
        putHoldings(id, "[{\"symbol\":\"QQQ\",\"shares\":10},{\"symbol\":\"VXUS\",\"shares\":40}]");

        String body = mvc.perform(get("/api/portfolios/" + id + "/analysis"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataSource").value("SIMULATED"))
                .andExpect(jsonPath("$.weeksOfHistory").value(261))
                .andExpect(jsonPath("$.growthOfTenThousand[0].value").value(10_000.0))
                .andReturn().getResponse().getContentAsString();

        List<Number> weights = JsonPath.read(body, "$.holdings[*].weight");
        assertThat(weights.stream().mapToDouble(Number::doubleValue).sum()).isCloseTo(1.0, within(1e-9));

        double volatility = JsonPath.<Number>read(body, "$.metrics.annualizedVolatility").doubleValue();
        double maxDrawdown = JsonPath.<Number>read(body, "$.metrics.maxDrawdown").doubleValue();
        assertThat(volatility).isPositive();
        assertThat(maxDrawdown).isBetween(-1.0, 0.0);

        List<Number> firstColumn = JsonPath.read(body, "$.correlations.matrix[*][0]");
        assertThat(firstColumn.get(0).doubleValue()).isCloseTo(1.0, within(1e-9));
    }

    @Test
    void projectsRetirementOutcomes() throws Exception {
        String id = createPortfolio("Retirement");
        putHoldings(id, "[{\"symbol\":\"SPY\",\"shares\":25}]");

        mvc.perform(post("/api/portfolios/" + id + "/projection").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"years":30,"annualContribution":6000,"targetValue":1000000,
                         "expectedReturn":0.07,"volatility":0.15,"paths":2000,"seed":1}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bands.length()").value(31))
                .andExpect(jsonPath("$.expectedReturn").value(0.07))
                .andExpect(jsonPath("$.probabilityOfReachingTarget").isNumber());
    }

    @Test
    void cachesPricesSoRepeatAnalysesDoNotCallTheProvider() throws Exception {
        String id = createPortfolio("Cache check");
        putHoldings(id, "[{\"symbol\":\"CACHE1\",\"shares\":1}]");

        mvc.perform(get("/api/portfolios/" + id + "/analysis")).andExpect(status().isOk());
        int callsAfterFirst = provider.calls();
        mvc.perform(get("/api/portfolios/" + id + "/analysis")).andExpect(status().isOk());

        assertThat(provider.calls()).isEqualTo(callsAfterFirst);
    }

    @Test
    void servesStaleCacheWhenTheProviderIsRateLimited() throws Exception {
        String id = createPortfolio("Stale");
        putHoldings(id, "[{\"symbol\":\"STALE1\",\"shares\":1}]");
        mvc.perform(get("/api/portfolios/" + id + "/analysis")).andExpect(status().isOk());

        jdbc.update("UPDATE price_refreshes SET fetched_at = now() - interval '2 days' WHERE symbol = 'STALE1'");
        provider.failNextFetch(MarketDataException.Reason.RATE_LIMITED);

        mvc.perform(get("/api/portfolios/" + id + "/analysis")).andExpect(status().isOk());
    }

    @Test
    void reportsRateLimitsWhenNothingIsCached() throws Exception {
        String id = createPortfolio("Quota");
        putHoldings(id, "[{\"symbol\":\"NEWSYM\",\"shares\":1}]");
        provider.failNextFetch(MarketDataException.Reason.RATE_LIMITED);

        mvc.perform(get("/api/portfolios/" + id + "/analysis"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("rate_limited"));
    }

    @Test
    void reportsUnknownSymbols() throws Exception {
        String id = createPortfolio("Typos");
        putHoldings(id, "[{\"symbol\":\"BADTKR\",\"shares\":1}]");

        mvc.perform(get("/api/portfolios/" + id + "/analysis"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("unknown_symbol"));
    }

    @Test
    void validatesInput() throws Exception {
        String id = createPortfolio("Validation");
        putHoldings(id, "[{\"symbol\":\"VTI\",\"shares\":-1}]").andExpect(status().isBadRequest());
        putHoldings(id, "[{\"symbol\":\"<script>\",\"shares\":1}]").andExpect(status().isBadRequest());
        mvc.perform(post("/api/portfolios").contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/portfolios/" + id + "/projection").contentType(MediaType.APPLICATION_JSON)
                .content("{\"years\":0,\"annualContribution\":0,\"targetValue\":0}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void explainsWhyAnEmptyPortfolioCannotBeAnalyzed() throws Exception {
        String id = createPortfolio("Empty");
        mvc.perform(get("/api/portfolios/" + id + "/analysis"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("no_holdings"));
    }

    @Test
    void returns404ForUnknownPortfoliosAndSupportsDelete() throws Exception {
        mvc.perform(get("/api/portfolios/00000000-0000-0000-0000-000000000000"))
                .andExpect(status().isNotFound());

        String id = createPortfolio("Temporary");
        mvc.perform(delete("/api/portfolios/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/portfolios/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void reportsWhichDataSourceIsActive() throws Exception {
        mvc.perform(get("/api/market/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dataSource").value("SIMULATED"));
    }

    private String createPortfolio(String name) throws Exception {
        String body = mvc.perform(post("/api/portfolios").contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"" + name + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.id");
    }

    private ResultActions putHoldings(String id, String holdingsJson) throws Exception {
        return mvc.perform(put("/api/portfolios/" + id + "/holdings").contentType(MediaType.APPLICATION_JSON)
                .content("{\"holdings\":" + holdingsJson + "}"));
    }
}
