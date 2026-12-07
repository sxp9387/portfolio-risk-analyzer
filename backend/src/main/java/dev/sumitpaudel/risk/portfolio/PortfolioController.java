package dev.sumitpaudel.risk.portfolio;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.sumitpaudel.risk.portfolio.PortfolioDtos.CreatePortfolioRequest;
import dev.sumitpaudel.risk.portfolio.PortfolioDtos.PortfolioResponse;
import dev.sumitpaudel.risk.portfolio.PortfolioDtos.ReplaceHoldingsRequest;

@RestController
@RequestMapping("/api/portfolios")
class PortfolioController {

    private final PortfolioService service;

    PortfolioController(PortfolioService service) {
        this.service = service;
    }

    @GetMapping
    List<PortfolioResponse> list() {
        return service.list().stream().map(p -> service.get(p.getId())).map(PortfolioResponse::of).toList();
    }

    @PostMapping
    ResponseEntity<PortfolioResponse> create(@Valid @RequestBody CreatePortfolioRequest request) {
        Portfolio portfolio = service.create(request.name());
        return ResponseEntity.created(URI.create("/api/portfolios/" + portfolio.getId()))
                .body(PortfolioResponse.of(portfolio));
    }

    @GetMapping("/{id}")
    PortfolioResponse get(@PathVariable UUID id) {
        return PortfolioResponse.of(service.get(id));
    }

    @PutMapping("/{id}/holdings")
    PortfolioResponse replaceHoldings(@PathVariable UUID id, @Valid @RequestBody ReplaceHoldingsRequest request) {
        service.replaceHoldings(id, request.holdings());
        return PortfolioResponse.of(service.get(id));
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        service.delete(id);
        return ResponseEntity.noContent().build();
    }
}
