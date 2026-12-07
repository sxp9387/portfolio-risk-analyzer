package dev.sumitpaudel.risk.portfolio;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PortfolioRepository extends JpaRepository<Portfolio, UUID> {

    List<Portfolio> findAllByOrderByCreatedAt();

    @EntityGraph(attributePaths = "holdings")
    Optional<Portfolio> findWithHoldingsById(UUID id);
}
