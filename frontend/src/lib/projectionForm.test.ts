import { describe, expect, it } from 'vitest'
import { INITIAL_FORM, parseProjectionForm } from './projectionForm'

describe('parseProjectionForm', () => {
  it('leaves return and volatility out when blank so the API uses history', () => {
    expect(parseProjectionForm(INITIAL_FORM)).toEqual({ years: 30, annualContribution: 6000, targetValue: 1_000_000 })
  })

  it('converts percent overrides to fractions', () => {
    expect(parseProjectionForm({ ...INITIAL_FORM, expectedReturn: '7', volatility: '15' })).toMatchObject({
      expectedReturn: 0.07,
      volatility: 0.15,
    })
  })

  it.each([
    [{ years: '0' }, /Years/],
    [{ years: '2.5' }, /Years/],
    [{ annualContribution: '-1' }, /contribution/],
    [{ annualContribution: '' }, /contribution/],
    [{ targetValue: 'x' }, /Target/],
    [{ expectedReturn: '80' }, /Expected return/],
    [{ volatility: '-3' }, /Volatility/],
  ])('rejects %o', (change, message) => {
    expect(parseProjectionForm({ ...INITIAL_FORM, ...change })).toMatch(message)
  })
})
