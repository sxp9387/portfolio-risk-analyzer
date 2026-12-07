import { describe, expect, it } from 'vitest'
import { cellColor } from './correlation'

describe('cellColor', () => {
  it('uses the positive pole for positive values and the negative pole otherwise', () => {
    expect(cellColor(1)).toBe('color-mix(in oklab, var(--series-1) 55%, var(--neutral-cell))')
    expect(cellColor(-0.5)).toBe('color-mix(in oklab, var(--series-2) 28%, var(--neutral-cell))')
  })

  it('is neutral at zero and transparent when undefined', () => {
    expect(cellColor(0)).toContain(' 0%')
    expect(cellColor(null)).toBe('transparent')
  })
})
