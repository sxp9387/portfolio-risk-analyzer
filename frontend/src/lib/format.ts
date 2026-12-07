const currency = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', maximumFractionDigits: 0 })
const compactCurrency = new Intl.NumberFormat('en-US', {
  style: 'currency',
  currency: 'USD',
  notation: 'compact',
  maximumFractionDigits: 1,
})
const price = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD', minimumFractionDigits: 2 })
const shares = new Intl.NumberFormat('en-US', { maximumFractionDigits: 6 })

export const formatCurrency = (value: number) => currency.format(value)
export const formatCompactCurrency = (value: number) => compactCurrency.format(value)
export const formatPrice = (value: number) => price.format(value)
export const formatShares = (value: number) => shares.format(value)

/** 0.0734 -> "7.3%"; signed adds "+" to positive values. */
export function formatPercent(value: number, { signed = false, digits = 1 } = {}): string {
  const text = `${(value * 100).toFixed(digits)}%`
  return signed && value > 0 ? `+${text}` : text
}

/** Sharpe ratio is undefined for a riskless portfolio; the API sends null. */
export function formatRatio(value: number | null): string {
  return value === null ? 'n/a' : value.toFixed(2)
}

export function formatDate(isoDate: string): string {
  return new Date(`${isoDate}T00:00:00Z`).toLocaleDateString('en-US', {
    year: 'numeric',
    month: 'short',
    day: 'numeric',
    timeZone: 'UTC',
  })
}

/** One axis tick at the first date of each calendar year, so no year label repeats. */
export function yearTicks(isoDates: string[]): string[] {
  return isoDates.filter((date, i) => i > 0 && date.slice(0, 4) !== isoDates[i - 1].slice(0, 4))
}
