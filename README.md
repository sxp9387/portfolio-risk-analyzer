# Portfolio Risk Analyzer

[![CI](https://github.com/sxp9387/portfolio-risk-analyzer/actions/workflows/ci.yml/badge.svg)](https://github.com/sxp9387/portfolio-risk-analyzer/actions/workflows/ci.yml)
![Java 17](https://img.shields.io/badge/Java-17-blue)
![Spring Boot 4](https://img.shields.io/badge/Spring%20Boot-4.2-6db33f)
![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)

A full-stack app for checking how risky a stock and ETF portfolio is. You enter your holdings and it pulls weekly price history. It then shows allocation, annualized return, volatility, Sharpe ratio, max drawdown, correlations, and a Monte Carlo projection of where the portfolio could be at retirement.

> Personal project built for learning. It is not investment advice.

![Dashboard screenshot](docs/screenshot.png)

## Features

- **Holdings editor**: tickers and share counts, validated on both client and server. Duplicate tickers are merged.
- **Risk and return metrics** from weekly dividend-adjusted closes over a 1, 3, 5 or 10 year lookback:
  - compound annualized return
  - annualized volatility (sample standard deviation × √52)
  - Sharpe ratio against a configurable risk-free rate
  - maximum drawdown
- **Growth of $10,000** chart, plus a per-holding table with weights, prices, return and volatility.
- **Correlation heatmap** of weekly returns. It uses a diverging color scale and always prints the number, so color is never the only cue.
- **Monte Carlo projection**: 5,000 seeded paths with yearly contributions. Shows 10th to 90th percentile fan bands, the median outcome, and the probability of reaching a target. Return and volatility default to the portfolio's own history and can be overridden.
- **Market data from Alpha Vantage** (`TIME_SERIES_WEEKLY_ADJUSTED`), cached in Postgres for 12 hours so the free-tier quota isn't wasted. If a refresh is rate-limited, the last cached prices are served.
- **Runs without an API key**: it falls back to repeatable simulated prices. A banner on every analysis makes clear the numbers are not real market data.
- **RFC 9457 problem-detail errors**, such as `unknown_symbol`, `rate_limited`, `insufficient_history` and `no_holdings`. The UI shows each one as a readable message.

## Tech stack

| Layer | Tools |
|---|---|
| Backend | Java 17, Spring Boot 4 (Web MVC, Data JPA, Validation, Actuator), Flyway, RestClient |
| Database | PostgreSQL 17 |
| Frontend | React 19, TypeScript, Vite, Recharts |
| Testing | JUnit 5, AssertJ, MockMvc, MockRestServiceServer, Testcontainers, JaCoCo, Vitest, Testing Library |
| Ops | Docker multi-stage builds, nginx (unprivileged), docker compose, GitHub Actions, Dependabot |

## Architecture

```mermaid
flowchart LR
    user([Browser]) --> nginx[nginx<br/>static React build]
    nginx -- /api --> api[Spring Boot API]
    api --> analysis[AnalysisService]
    analysis --> math[RiskMath and<br/>MonteCarloSimulator<br/>pure Java]
    analysis --> market[MarketDataService<br/>read-through cache]
    market --> db[(PostgreSQL<br/>portfolios, holdings,<br/>price_history)]
    market --> provider{PriceProvider}
    provider -- API key set --> av[Alpha Vantage]
    provider -- no key --> sim[Simulated prices<br/>labeled SIMULATED]
    api --> db
```

How an analysis request flows:

```mermaid
sequenceDiagram
    participant UI
    participant API as AnalysisService
    participant MD as MarketDataService
    participant DB as Postgres
    participant AV as Alpha Vantage
    UI->>API: GET /api/portfolios/{id}/analysis?years=5
    loop each holding
        API->>MD: weeklyPrices(symbol)
        MD->>DB: last refresh fresh?
        alt cached within 12h
            DB-->>MD: price_history rows
        else stale or missing
            MD->>AV: TIME_SERIES_WEEKLY_ADJUSTED
            AV-->>MD: prices (or quota note)
            MD->>DB: replace cached rows
        end
    end
    API->>API: align dates, weights, returns, metrics
    API-->>UI: metrics, holdings, growth, correlations
```

### Key design decisions

- **The financial math is plain Java with no Spring dependencies** (`analytics/`), so every formula is unit-tested against values worked out by hand.
- **The Monte Carlo draws lognormal yearly growth.** The parameters are chosen so the arithmetic mean and standard deviation match the inputs, which means a simulated balance can never go below zero.
- **Price series are aligned to the weeks every holding has data for** before computing returns. This keeps a recently listed ETF from misaligning the portfolio's return series.
- **Alpha Vantage returns HTTP 200 even on errors**, so the client inspects the body to tell an unknown symbol (422) from a quota limit (503).

## Run it

You need Docker. Then:

```bash
cp .env.example .env        # optional: add ALPHA_VANTAGE_API_KEY for real prices
docker compose up --build
```

Open http://localhost:3000 and click **Add sample portfolio**.

Without a key, the app uses simulated prices and says so on screen. A free key is available at https://www.alphavantage.co/support/#api-key. The free tier allows a small number of requests per day, so the 12-hour cache matters.

### Local development

```bash
# API on :8080 (needs Docker for the Testcontainers Postgres)
cd backend && ./mvnw spring-boot:test-run

# UI on :5173, proxies /api to :8080
cd frontend && npm install && npm run dev
```

### Tests

```bash
cd backend && ./mvnw verify      # 40 tests; JaCoCo report in target/site/jacoco
cd frontend && npm run coverage  # 32 tests
```

Last measured locally: backend line coverage was 96.1% overall and 99.2% for the `analytics` package. Frontend line coverage was 100% for `src/lib`.

## API

| Method | Path | Purpose |
|---|---|---|
| GET | `/api/portfolios` | List portfolios |
| POST | `/api/portfolios` | Create `{ "name": "..." }` |
| GET | `/api/portfolios/{id}` | Get one with holdings |
| PUT | `/api/portfolios/{id}/holdings` | Replace holdings `{ "holdings": [{ "symbol": "VTI", "shares": 10 }] }` |
| DELETE | `/api/portfolios/{id}` | Delete |
| GET | `/api/portfolios/{id}/analysis?years=5` | Metrics, allocation, growth, correlations |
| POST | `/api/portfolios/{id}/projection` | Monte Carlo `{ "years": 30, "annualContribution": 6000, "targetValue": 1000000 }` |
| GET | `/api/market/status` | Which price source is active |

## Screenshots / demo

- Dashboard: see above (`docs/screenshot.png`, simulated data).
- _Placeholder for a GIF of the holdings editor and Monte Carlo projection._

## What I learned

- **Annualizing returns correctly.** Averaging weekly returns overstates growth: +50% followed by −50% averages 0% but loses 25%. I used geometric compounding for reported returns, and kept the arithmetic mean only where the Monte Carlo needs it.
- **Making randomness testable.** I seeded the simulator and checked statistical properties rather than exact numbers: zero volatility should match the future-value formula, the mean growth factor should be about 1 + m, and percentiles should stay in order.
- **Working with a rate-limited data provider.** That led to a read-through cache, serving stale data when a refresh fails, and inspecting response bodies, because the provider doesn't use HTTP status codes for errors.
- **JPA flush ordering.** Hibernate runs inserts before orphan deletes, which can trip a unique constraint when holdings are replaced. I flushed the deletes first and added an integration test against real Postgres that keeps the same ticker across a replace.

## License

[MIT](LICENSE)
