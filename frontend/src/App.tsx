import { lazy, Suspense, useEffect, useState } from 'react'
import { AllocationTable } from './components/AllocationTable'
import { CorrelationMatrix } from './components/CorrelationMatrix'
import { HoldingsEditor } from './components/HoldingsEditor'
import { MetricTiles } from './components/MetricTiles'
import { ProjectionPanel } from './components/ProjectionPanel'
import { api, type Holding, type Portfolio, type PortfolioAnalysis, type Projection, type ProjectionRequest } from './lib/api'
import { formatDate } from './lib/format'
import { SAMPLE_HOLDINGS } from './lib/holdings'

const GrowthChart = lazy(() => import('./components/GrowthChart'))

const LOOKBACK_OPTIONS = [1, 3, 5, 10] as const

function message(error: unknown): string {
  return error instanceof Error ? error.message : 'Something went wrong.'
}

export default function App() {
  const [portfolios, setPortfolios] = useState<Portfolio[] | null>(null)
  const [selectedId, setSelectedId] = useState<string | null>(null)
  const [loadError, setLoadError] = useState<string | null>(null)
  const [newName, setNewName] = useState('')

  const [lookback, setLookback] = useState<number>(5)
  const [analysis, setAnalysis] = useState<PortfolioAnalysis | null>(null)
  const [analysisError, setAnalysisError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const [projection, setProjection] = useState<Projection | null>(null)
  const [projectionError, setProjectionError] = useState<string | null>(null)
  const [projecting, setProjecting] = useState(false)

  const selected = portfolios?.find((p) => p.id === selectedId) ?? null

  async function runAnalysis(id: string, years: number) {
    setBusy(true)
    setAnalysisError(null)
    try {
      setAnalysis(await api.analyze(id, years))
    } catch (e) {
      setAnalysis(null)
      setAnalysisError(message(e))
    } finally {
      setBusy(false)
    }
  }

  function select(portfolio: Portfolio | undefined, years = lookback) {
    setSelectedId(portfolio?.id ?? null)
    setAnalysis(null)
    setProjection(null)
    setAnalysisError(null)
    if (portfolio && portfolio.holdings.length > 0) {
      void runAnalysis(portfolio.id, years)
    }
  }

  function changeLookback(years: number) {
    setLookback(years)
    select(selected ?? undefined, years)
  }

  useEffect(() => {
    api
      .listPortfolios()
      .then((list) => {
        setPortfolios(list)
        select(list[0])
      })
      .catch((e) => setLoadError(message(e)))
    // Load once on mount.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [])

  function replacePortfolio(updated: Portfolio) {
    setPortfolios((list) => (list ?? []).map((p) => (p.id === updated.id ? updated : p)))
  }

  async function createPortfolio(name: string, holdings?: Holding[]) {
    try {
      let created = await api.createPortfolio(name)
      if (holdings) created = await api.saveHoldings(created.id, holdings)
      setPortfolios((list) => [...(list ?? []), created])
      select(created)
      setNewName('')
    } catch (e) {
      setLoadError(message(e))
    }
  }

  async function deleteSelected() {
    if (!selected) return
    try {
      await api.deletePortfolio(selected.id)
      const remaining = (portfolios ?? []).filter((p) => p.id !== selected.id)
      setPortfolios(remaining)
      select(remaining[0])
    } catch (e) {
      setLoadError(message(e))
    }
  }

  async function saveHoldings(holdings: Holding[]) {
    if (!selected) return
    setBusy(true)
    try {
      const updated = await api.saveHoldings(selected.id, holdings)
      replacePortfolio(updated)
      setProjection(null)
      await runAnalysis(updated.id, lookback)
    } catch (e) {
      setAnalysisError(message(e))
      setBusy(false)
    }
  }

  async function runProjection(request: ProjectionRequest) {
    if (!selected) return
    setProjecting(true)
    setProjectionError(null)
    try {
      setProjection(await api.project(selected.id, request))
    } catch (e) {
      setProjectionError(message(e))
    } finally {
      setProjecting(false)
    }
  }

  return (
    <div className="app viz-root">
      <header className="app__header">
        <h1>Portfolio Risk Analyzer</h1>
        <p className="app__subtitle">
          Allocation, historical return and risk, and a Monte Carlo projection for your holdings.
        </p>
      </header>

      <main className="app__main">
        {loadError && (
          <p className="banner banner--error" role="alert">
            {loadError}
          </p>
        )}

        <section className="card toolbar" aria-label="Portfolios">
          {portfolios && portfolios.length > 0 && (
            <label className="field field--inline">
              <span className="field__label">Portfolio</span>
              <select value={selectedId ?? ''} onChange={(e) => select(portfolios.find((p) => p.id === e.target.value))}>
                {portfolios.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name}
                  </option>
                ))}
              </select>
            </label>
          )}
          <form
            className="toolbar__create"
            onSubmit={(e) => {
              e.preventDefault()
              if (newName.trim()) void createPortfolio(newName.trim())
            }}
          >
            <input
              aria-label="New portfolio name"
              placeholder="New portfolio name"
              value={newName}
              maxLength={100}
              onChange={(e) => setNewName(e.target.value)}
            />
            <button type="submit" className="button button--secondary" disabled={!newName.trim()}>
              Create
            </button>
          </form>
          <button
            type="button"
            className="button button--secondary"
            onClick={() => void createPortfolio('Sample three-fund portfolio', SAMPLE_HOLDINGS)}
          >
            Add sample portfolio
          </button>
          {selected && (
            <button type="button" className="button button--danger" onClick={() => void deleteSelected()}>
              Delete “{selected.name}”
            </button>
          )}
        </section>

        {portfolios === null && !loadError && <p className="muted">Loading portfolios…</p>}
        {portfolios?.length === 0 && (
          <p className="muted">Create a portfolio or add the sample one to get started.</p>
        )}

        {selected && (
          <div className="layout">
            <aside className="layout__side">
              <HoldingsEditor key={selected.id} holdings={selected.holdings} saving={busy} onSave={saveHoldings} />
            </aside>

            <div className="layout__main">
              {analysis?.dataSource === 'SIMULATED' && (
                <p className="banner banner--warning" role="status">
                  <strong>Simulated prices.</strong> No Alpha Vantage API key is configured, so these numbers come
                  from generated sample data, not real market history.
                </p>
              )}
              {analysisError && (
                <p className="banner banner--error" role="alert">
                  {analysisError}
                </p>
              )}
              {busy && !analysis && <p className="muted">Fetching prices and analyzing…</p>}

              {analysis && (
                <>
                  <div className="analysis__header">
                    <p className="muted">
                      Weekly adjusted closes through {formatDate(analysis.asOf)} ({analysis.weeksOfHistory} weeks)
                    </p>
                    <div className="segmented" role="group" aria-label="Lookback period">
                      {LOOKBACK_OPTIONS.map((years) => (
                        <button
                          key={years}
                          type="button"
                          aria-pressed={lookback === years}
                          onClick={() => changeLookback(years)}
                        >
                          {years}Y
                        </button>
                      ))}
                    </div>
                  </div>
                  <MetricTiles analysis={analysis} />
                  <Suspense fallback={<div className="card chart-placeholder">Loading chart…</div>}>
                    <GrowthChart analysis={analysis} />
                  </Suspense>
                  <AllocationTable holdings={analysis.holdings} />
                  <CorrelationMatrix correlations={analysis.correlations} />
                  <ProjectionPanel
                    key={analysis.portfolioId}
                    metrics={analysis.metrics}
                    projection={projection}
                    running={projecting}
                    error={projectionError}
                    onRun={(request) => void runProjection(request)}
                  />
                </>
              )}
            </div>
          </div>
        )}
      </main>

      <footer className="app__footer">
        Personal project for learning. Past performance does not predict future results; not investment advice.
      </footer>
    </div>
  )
}
