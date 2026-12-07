import { describe, expect, it } from 'vitest'
import { formatCompactCurrency, formatCurrency, formatDate, formatPercent, formatRatio, formatShares } from './format'

describe('format', () => {
  it('formats currency without cents and compactly for axes', () => {
    expect(formatCurrency(1234567.89)).toBe('$1,234,568')
    expect(formatCompactCurrency(1_250_000)).toBe('$1.3M')
  })

  it('formats fractions as percentages, optionally signed', () => {
    expect(formatPercent(0.0734)).toBe('7.3%')
    expect(formatPercent(0.0734, { signed: true })).toBe('+7.3%')
    expect(formatPercent(-0.185, { signed: true })).toBe('-18.5%')
    expect(formatPercent(0.5, { digits: 0 })).toBe('50%')
  })

  it('shows n/a for an undefined Sharpe ratio', () => {
    expect(formatRatio(null)).toBe('n/a')
    expect(formatRatio(0.8437)).toBe('0.84')
  })

  it('formats ISO dates without shifting the day across time zones', () => {
    expect(formatDate('2026-12-04')).toBe('Dec 4, 2026')
  })

  it('keeps fractional shares', () => {
    expect(formatShares(12.5)).toBe('12.5')
  })
})
