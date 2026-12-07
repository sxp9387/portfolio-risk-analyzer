import { describe, expect, it } from 'vitest'
import { holdingsToRows, rowsToHoldings, validateRows } from './holdings'

describe('holdings rows', () => {
  it('ignores blank rows and accepts valid ones', () => {
    const rows = [
      { key: 0, symbol: 'vti', shares: '10' },
      { key: 1, symbol: '', shares: '' },
      { key: 2, symbol: 'BRK.B', shares: '0.5' },
    ]
    expect(validateRows(rows).size).toBe(0)
    expect(rowsToHoldings(rows)).toEqual([
      { symbol: 'VTI', shares: 10 },
      { symbol: 'BRK.B', shares: 0.5 },
    ])
  })

  it('flags bad tickers and non-positive shares per row', () => {
    const errors = validateRows([
      { key: 0, symbol: '1ABC', shares: '5' },
      { key: 1, symbol: 'VTI', shares: '0' },
      { key: 2, symbol: 'BND', shares: '' },
      { key: 3, symbol: '', shares: 'abc' },
    ])
    expect(errors.get(0)).toEqual({ symbol: expect.any(String) })
    expect(errors.get(1)).toEqual({ shares: expect.any(String) })
    expect(errors.get(2)).toEqual({ shares: expect.any(String) })
    expect(errors.get(3)).toEqual({ symbol: expect.any(String), shares: expect.any(String) })
  })

  it('round-trips holdings to editable rows', () => {
    expect(holdingsToRows([{ symbol: 'VTI', shares: 3 }], 5)).toEqual([{ key: 5, symbol: 'VTI', shares: '3' }])
  })
})
