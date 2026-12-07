package dev.sumitpaudel.risk.analysis;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import dev.sumitpaudel.risk.analysis.AnalysisDtos.PortfolioAnalysis;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.Projection;
import dev.sumitpaudel.risk.analysis.AnalysisDtos.ProjectionRequest;
import dev.sumitpaudel.risk.market.MarketDataService;

@RestController
class AnalysisController {

    private final AnalysisService analysis;
    private final MarketDataService marketData;

    AnalysisController(AnalysisService analysis, MarketDataService marketData) {
        this.analysis = analysis;
        this.marketData = marketData;
    }

    @GetMapping("/api/portfolios/{id}/analysis")
    PortfolioAnalysis analyze(@PathVariable UUID id,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int years) {
        return analysis.analyze(id, years);
    }

    @PostMapping("/api/portfolios/{id}/projection")
    Projection project(@PathVariable UUID id, @Valid @RequestBody ProjectionRequest request) {
        return analysis.project(id, request);
    }

    @GetMapping("/api/market/status")
    Map<String, String> marketStatus() {
        return Map.of("dataSource", marketData.activeSource().name());
    }
}
