import { render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import App from './App'
import type { Holding, Portfolio, PortfolioAnalysis, Projection } from './lib/api'

/** A tiny in-memory stand-in for the Spring Boot API. */
function fakeApi(initial: Portfolio[] = []) {
  const portfolios = new Map(initial.map((p) => [p.id, structuredClone(p)]))
  let nextId = 1
  const calls: { method: string; path: string; body?: unknown }[] = []

  const analysisFor = (p: Portfolio): PortfolioAnalysis => {
    if (p.holdings.some((h) => h.symbol === 'NOPE')) {
      throw Object.assign(new Error(), { status: 422, detail: 'Unknown symbol: NOPE', code: 'unknown_symbol' })
    }
    const total = p.holdings.reduce((sum, h) => sum + h.shares * 100, 0)
    return {
      portfolioId: p.id,
      dataSource: 'SIMULATED',
      asOf: '2026-12-04',
      weeksOfHistory: 261,
      totalValue: total,
      metrics: {
        annualizedReturn: 0.0812,
        annualizedVolatility: 0.1534,
        sharpeRatio: 0.27,
        maxDrawdown: -0.2141,
        riskFreeRate: 0.04,
        expectedAnnualReturn: 0.092,
      },
      holdings: p.holdings.map((h) => ({
        symbol: h.symbol,
        shares: h.shares,
        price: 100,
        marketValue: h.shares * 100,
        weight: (h.shares * 100) / total,
        annualizedReturn: 0.08,
        annualizedVolatility: 0.15,
      })),
      growthOfTenThousand: [
        { date: '2021-12-10', value: 10_000 },
        { date: '2026-12-04', value: 14_772 },
      ],
      correlations: {
        symbols: p.holdings.map((h) => h.symbol),
        matrix: p.holdings.map((_, i) => p.holdings.map((__, j) => (i === j ? 1 : 0.42))),
      },
    }
  }

  const projection: Projection = {
    dataSource: 'SIMULATED',
    startingValue: 26_000,
    expectedReturn: 0.07,
    volatility: 0.15,
    paths: 5000,
    probabilityOfReachingTarget: 0.63,
    bands: [0, 1, 2].map((year) => ({
      year,
      p10: 20_000 + year,
      p25: 23_000 + year,
      p50: 26_000 + year * 1000,
      p75: 29_000 + year,
      p90: 32_000 + year,
    })),
  }

  const handler = async (path: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET'
    const body = init?.body ? JSON.parse(String(init.body)) : undefined
    calls.push({ method, path, body })
    const [route] = path.split('?')
    const id = route.split('/')[3]

    if (route === '/api/portfolios' && method === 'GET') return Response.json([...portfolios.values()])
    if (route === '/api/portfolios' && method === 'POST') {
      const created = { id: `p${nextId++}`, name: body.name, holdings: [] as Holding[] }
      portfolios.set(created.id, created)
      return Response.json(created, { status: 201 })
    }
    const portfolio = portfolios.get(id)
    if (!portfolio) return Response.json({ detail: 'Portfolio not found' }, { status: 404 })
    if (route.endsWith('/holdings')) {
      portfolio.holdings = body.holdings
      return Response.json(portfolio)
    }
    if (route.endsWith('/analysis')) {
      try {
        return Response.json(analysisFor(portfolio))
      } catch (e) {
        const err = e as { status: number; detail: string; code: string }
        return Response.json({ detail: err.detail, code: err.code }, { status: err.status })
      }
    }
    if (route.endsWith('/projection')) return Response.json(projection)
    if (method === 'DELETE') {
      portfolios.delete(id)
      return new Response(null, { status: 204 })
    }
    return Response.json({ detail: 'Not handled' }, { status: 500 })
  }

  return { handler, calls }
}

let api: ReturnType<typeof fakeApi>

function useApi(initial?: Portfolio[]) {
  api = fakeApi(initial)
  vi.stubGlobal('fetch', vi.fn(api.handler))
}

beforeEach(() => useApi())
afterEach(() => vi.unstubAllGlobals())

const existing: Portfolio = {
  id: 'p-existing',
  name: 'Retirement',
  holdings: [
    { symbol: 'VTI', shares: 100 },
    { symbol: 'BND', shares: 50 },
  ],
}

describe('App', () => {
  it('invites the user to start when there are no portfolios', async () => {
    render(<App />)
    expect(await screen.findByText(/Create a portfolio or add the sample one/)).toBeInTheDocument()
  })

  it('analyzes the first portfolio on load and labels simulated data', async () => {
    useApi([existing])
    render(<App />)

    expect(await screen.findByText('Simulated prices.')).toBeInTheDocument()
    expect(screen.getByText('$15,000')).toBeInTheDocument()
    expect(screen.getByText('+8.1%')).toBeInTheDocument()
    expect(screen.getByText('15.3%')).toBeInTheDocument()
    expect(screen.getByText('-21.4%')).toBeInTheDocument()

    const allocation = screen.getByRole('heading', { name: /Allocation/ }).closest('section')!
    const rows = within(allocation).getAllByRole('row')
    expect(within(rows[1]).getByRole('rowheader')).toHaveTextContent('VTI')
    expect(within(rows[1]).getByText('66.7%')).toBeInTheDocument()
  })

  it('creates the sample portfolio and analyzes it', async () => {
    const user = userEvent.setup()
    render(<App />)

    await user.click(await screen.findByRole('button', { name: 'Add sample portfolio' }))

    expect(await screen.findByRole('heading', { name: 'Growth of $10,000' })).toBeInTheDocument()
    const save = api.calls.find((c) => c.path.endsWith('/holdings'))
    expect(save?.body).toEqual({
      holdings: [
        { symbol: 'VTI', shares: 60 },
        { symbol: 'VXUS', shares: 120 },
        { symbol: 'BND', shares: 80 },
      ],
    })
  })

  it('validates holdings before saving', async () => {
    const user = userEvent.setup()
    render(<App />)
    await user.type(await screen.findByLabelText('New portfolio name'), 'Growth')
    await user.click(screen.getByRole('button', { name: 'Create' }))

    await user.type(await screen.findByLabelText('Ticker 1'), '123')
    await user.type(screen.getByLabelText('Shares 1'), '0')
    await user.click(screen.getByRole('button', { name: 'Save and analyze' }))

    expect(screen.getByRole('alert')).toHaveTextContent(/Enter a ticker.*Shares must be greater than 0/)
    expect(api.calls.some((c) => c.path.endsWith('/holdings'))).toBe(false)
  })

  it('saves edited holdings, uppercasing tickers', async () => {
    const user = userEvent.setup()
    useApi([existing])
    render(<App />)
    await screen.findByText('Simulated prices.')

    await user.click(screen.getByRole('button', { name: 'Add holding' }))
    await user.type(screen.getByLabelText('Ticker 3'), 'vxus')
    await user.type(screen.getByLabelText('Shares 3'), '25')
    await user.click(screen.getByRole('button', { name: 'Save and analyze' }))

    await waitFor(() => expect(screen.getAllByRole('rowheader', { name: 'VXUS' }).length).toBeGreaterThan(0))
    expect(api.calls.find((c) => c.path.endsWith('/holdings'))?.body).toEqual({
      holdings: [
        { symbol: 'VTI', shares: 100 },
        { symbol: 'BND', shares: 50 },
        { symbol: 'VXUS', shares: 25 },
      ],
    })
  })

  it('shows API errors such as unknown symbols', async () => {
    useApi([{ ...existing, holdings: [{ symbol: 'NOPE', shares: 1 }] }])
    render(<App />)
    expect(await screen.findByRole('alert')).toHaveTextContent('Unknown symbol: NOPE')
  })

  it('re-analyzes when the lookback changes', async () => {
    const user = userEvent.setup()
    useApi([existing])
    render(<App />)
    await screen.findByText('Simulated prices.')

    await user.click(screen.getByRole('button', { name: '10Y' }))

    await waitFor(() => expect(api.calls.some((c) => c.path.endsWith('analysis?years=10'))).toBe(true))
    expect(await screen.findByRole('button', { name: '10Y' })).toHaveAttribute('aria-pressed', 'true')
  })

  it('runs a Monte Carlo projection with history-based defaults', async () => {
    const user = userEvent.setup()
    useApi([existing])
    render(<App />)
    await screen.findByText('Simulated prices.')

    expect(screen.getByPlaceholderText('9.2')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: 'Run 5,000 simulations' }))

    expect(await screen.findByText('63%')).toBeInTheDocument()
    const median = screen.getByText('Median outcome').closest('div')!
    expect(within(median).getByText('$28,000')).toBeInTheDocument()
    expect(api.calls.find((c) => c.path.endsWith('/projection'))?.body).toEqual({
      years: 30,
      annualContribution: 6000,
      targetValue: 1_000_000,
    })
  })

  it('deletes the selected portfolio', async () => {
    const user = userEvent.setup()
    useApi([existing])
    render(<App />)
    await user.click(await screen.findByRole('button', { name: 'Delete “Retirement”' }))
    expect(await screen.findByText(/Create a portfolio or add the sample one/)).toBeInTheDocument()
  })
})
