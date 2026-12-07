package dev.sumitpaudel.risk.portfolio;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

@Entity
@Table(name = "portfolios")
public class Portfolio {

    @Id
    private UUID id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "portfolio", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("symbol")
    private List<Holding> holdings = new ArrayList<>();

    protected Portfolio() {
    }

    public Portfolio(String name, Instant now) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.createdAt = now;
    }

    public void clearHoldings() {
        holdings.clear();
    }

    /** Symbols are expected to be unique and normalized by the caller. */
    public void addHoldings(List<Holding.Spec> specs) {
        for (Holding.Spec spec : specs) {
            holdings.add(new Holding(this, spec.symbol(), spec.shares()));
        }
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void rename(String newName) {
        this.name = newName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<Holding> getHoldings() {
        return holdings;
    }
}
