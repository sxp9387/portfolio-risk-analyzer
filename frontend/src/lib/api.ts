export type DataSource = 'ALPHA_VANTAGE' | 'SIMULATED'

export interface Holding {
  symbol: string
  shares: number
}

export interface Portfolio {
  id: string
  name: string
  holdings: Holding[]
}

export interface Metrics {
  annualizedReturn: number
  annualizedVolatility: number
  sharpeRatio: number | null
  maxDrawdown: number
  riskFreeRate: number
  expectedAnnualReturn: number
}

export interface HoldingAnalysis {
  symbol: string
  shares: number
  price: number
  marketValue: number
  weight: number
  annualizedReturn: number
  annualizedVolatility: number
}

export interface PortfolioAnalysis {
  portfolioId: string
  dataSource: DataSource
  asOf: string
  weeksOfHistory: number
  totalValue: number
  metrics: Metrics
  holdings: HoldingAnalysis[]
  growthOfTenThousand: { date: string; value: number }[]
  correlations: { symbols: string[]; matrix: (number | null)[][] }
}

export interface ProjectionRequest {
  years: number
  annualContribution: number
  targetValue: number
  expectedReturn?: number
  volatility?: number
}

export interface YearBand {
  year: number
  p10: number
  p25: number
  p50: number
  p75: number
  p90: number
}

export interface Projection {
  dataSource: DataSource
  startingValue: number
  expectedReturn: number
  volatility: number
  paths: number
  probabilityOfReachingTarget: number
  bands: YearBand[]
}

/** Error carrying the API's RFC 9457 problem detail message. */
export class ApiError extends Error {
  readonly status: number
  readonly code: string | undefined

  constructor(status: number, message: string, code?: string) {
    super(message)
    this.status = status
    this.code = code
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: init?.body ? { 'Content-Type': 'application/json' } : undefined,
  })
  if (!response.ok) {
    throw await toApiError(response)
  }
  if (response.status === 204) {
    return undefined as T
  }
  return (await response.json()) as T
}

export async function toApiError(response: Response): Promise<ApiError> {
  try {
    const problem = (await response.json()) as { detail?: string; code?: string; title?: string }
    return new ApiError(response.status, problem.detail ?? problem.title ?? response.statusText, problem.code)
  } catch {
    return new ApiError(response.status, `Request failed with status ${response.status}`)
  }
}

export const api = {
  listPortfolios: () => request<Portfolio[]>('/api/portfolios'),

  createPortfolio: (name: string) =>
    request<Portfolio>('/api/portfolios', { method: 'POST', body: JSON.stringify({ name }) }),

  deletePortfolio: (id: string) => request<void>(`/api/portfolios/${id}`, { method: 'DELETE' }),

  saveHoldings: (id: string, holdings: Holding[]) =>
    request<Portfolio>(`/api/portfolios/${id}/holdings`, {
      method: 'PUT',
      body: JSON.stringify({ holdings }),
    }),

  analyze: (id: string, years: number) =>
    request<PortfolioAnalysis>(`/api/portfolios/${id}/analysis?years=${years}`),

  project: (id: string, body: ProjectionRequest) =>
    request<Projection>(`/api/portfolios/${id}/projection`, { method: 'POST', body: JSON.stringify(body) }),
}
