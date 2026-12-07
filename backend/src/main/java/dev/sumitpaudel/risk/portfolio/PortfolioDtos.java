package dev.sumitpaudel.risk.portfolio;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class PortfolioDtos {

    private PortfolioDtos() {
    }

    public record CreatePortfolioRequest(@NotBlank @Size(max = 100) String name) {
    }

    public record HoldingInput(
            @NotBlank @Pattern(regexp = "^[A-Za-z][A-Za-z0-9.\\-]{0,11}$", message = "is not a valid ticker") String symbol,
            @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("1000000000") BigDecimal shares) {
    }

    public record ReplaceHoldingsRequest(@NotNull @Size(max = 25) List<@Valid HoldingInput> holdings) {
    }

    public record HoldingResponse(String symbol, BigDecimal shares) {
    }

    public record PortfolioResponse(UUID id, String name, List<HoldingResponse> holdings) {

        static PortfolioResponse of(Portfolio portfolio) {
            return new PortfolioResponse(portfolio.getId(), portfolio.getName(), portfolio.getHoldings().stream()
                    .map(h -> new HoldingResponse(h.getSymbol(), h.getShares()))
                    .toList());
        }
    }
}
