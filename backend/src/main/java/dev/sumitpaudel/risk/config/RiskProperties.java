package dev.sumitpaudel.risk.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("risk")
public record RiskProperties(double riskFreeRate, MarketData marketData) {

    public record MarketData(String alphaVantageApiKey, String baseUrl, Duration cacheTtl) {

        public boolean hasApiKey() {
            return alphaVantageApiKey != null && !alphaVantageApiKey.isBlank();
        }
    }
}
