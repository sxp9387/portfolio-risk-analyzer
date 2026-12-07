package dev.sumitpaudel.risk.config;

import java.time.Clock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import dev.sumitpaudel.risk.market.AlphaVantageClient;
import dev.sumitpaudel.risk.market.PriceProvider;
import dev.sumitpaudel.risk.market.SimulatedPriceProvider;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableConfigurationProperties(RiskProperties.class)
public class AppConfig {

    private static final Logger log = LoggerFactory.getLogger(AppConfig.class);

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }

    /** Real prices when an API key is configured; otherwise clearly labeled simulated prices. */
    @Bean
    PriceProvider priceProvider(RiskProperties properties, 
            ObjectMapper objectMapper, Clock clock) {
        RiskProperties.MarketData settings = properties.marketData();
        if (settings.hasApiKey()) {
            return new AlphaVantageClient(RestClient.builder().baseUrl(settings.baseUrl()).build(), objectMapper,
                    settings.alphaVantageApiKey());
        }
        log.warn("ALPHA_VANTAGE_API_KEY is not set: serving SIMULATED prices. Results are not real market data.");
        return new SimulatedPriceProvider(clock);
    }
}
