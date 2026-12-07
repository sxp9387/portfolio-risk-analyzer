import type { Holding } from './api'

export interface HoldingRow {
  key: number
  symbol: string
  shares: string
}

export interface RowErrors {
  symbol?: string
  shares?: string
}

const TICKER = /^[A-Za-z][A-Za-z0-9.-]{0,11}$/

/** Blank rows are ignored; every other row must have a ticker and a positive share count. */
export function validateRows(rows: HoldingRow[]): Map<number, RowErrors> {
  const errors = new Map<number, RowErrors>()
  for (const row of rows) {
    if (isBlank(row)) continue
    const rowErrors: RowErrors = {}
    if (!TICKER.test(row.symbol.trim())) {
      rowErrors.symbol = 'Enter a ticker like VTI or BRK.B'
    }
    const shares = Number(row.shares)
    if (row.shares.trim() === '' || !Number.isFinite(shares) || shares <= 0) {
      rowErrors.shares = 'Shares must be greater than 0'
    }
    if (rowErrors.symbol || rowErrors.shares) {
      errors.set(row.key, rowErrors)
    }
  }
  return errors
}

export function rowsToHoldings(rows: HoldingRow[]): Holding[] {
  return rows
    .filter((row) => !isBlank(row))
    .map((row) => ({ symbol: row.symbol.trim().toUpperCase(), shares: Number(row.shares) }))
}

export function holdingsToRows(holdings: Holding[], firstKey = 0): HoldingRow[] {
  return holdings.map((h, i) => ({ key: firstKey + i, symbol: h.symbol, shares: String(h.shares) }))
}

function isBlank(row: HoldingRow): boolean {
  return row.symbol.trim() === '' && row.shares.trim() === ''
}

/** A diversified three-fund starting point for exploring the app. */
export const SAMPLE_HOLDINGS: Holding[] = [
  { symbol: 'VTI', shares: 60 },
  { symbol: 'VXUS', shares: 120 },
  { symbol: 'BND', shares: 80 },
]
