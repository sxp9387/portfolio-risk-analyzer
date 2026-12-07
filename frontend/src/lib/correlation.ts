/** Diverging fill: series-1 for positive, series-2 for negative, neutral gray at zero. */
export function cellColor(value: number | null): string {
  if (value === null) return 'transparent'
  const strength = Math.round(Math.min(Math.abs(value), 1) * 55)
  const pole = value >= 0 ? 'var(--series-1)' : 'var(--series-2)'
  return `color-mix(in oklab, ${pole} ${strength}%, var(--neutral-cell))`
}
