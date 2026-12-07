package dev.sumitpaudel.risk.portfolio;

import java.math.BigDecimal;
import java.util.UUID;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "holdings")
public class Holding {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "portfolio_id")
    private Portfolio portfolio;

    @Column(nullable = false)
    private String symbol;

    @Column(nullable = false, precision = 20, scale = 6)
    private BigDecimal shares;

    protected Holding() {
    }

    Holding(Portfolio portfolio, String symbol, BigDecimal shares) {
        this.id = UUID.randomUUID();
        this.portfolio = portfolio;
        this.symbol = symbol;
        this.shares = shares;
    }

    public String getSymbol() {
        return symbol;
    }

    public BigDecimal getShares() {
        return shares;
    }

    public record Spec(String symbol, BigDecimal shares) {
    }
}
