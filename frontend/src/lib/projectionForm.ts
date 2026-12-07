import type { ProjectionRequest } from './api'

export interface FormState {
  years: string
  annualContribution: string
  targetValue: string
  expectedReturn: string
  volatility: string
}

export const INITIAL_FORM: FormState = {
  years: '30',
  annualContribution: '6000',
  targetValue: '1000000',
  expectedReturn: '',
  volatility: '',
}

/** Turns the form into a request, or returns an error message. Percent fields are entered as 7 for 7%. */
export function parseProjectionForm(form: FormState): ProjectionRequest | string {
  const years = Number(form.years)
  const annualContribution = Number(form.annualContribution)
  const targetValue = Number(form.targetValue)
  if (!Number.isInteger(years) || years < 1 || years > 60) return 'Years must be a whole number from 1 to 60.'
  if (!Number.isFinite(annualContribution) || annualContribution < 0 || form.annualContribution.trim() === '')
    return 'Annual contribution must be 0 or more.'
  if (!Number.isFinite(targetValue) || targetValue < 0 || form.targetValue.trim() === '')
    return 'Target must be 0 or more.'

  const request: ProjectionRequest = { years, annualContribution, targetValue }
  if (form.expectedReturn.trim() !== '') {
    const value = Number(form.expectedReturn)
    if (!Number.isFinite(value) || value < -50 || value > 50) return 'Expected return must be between -50% and 50%.'
    request.expectedReturn = value / 100
  }
  if (form.volatility.trim() !== '') {
    const value = Number(form.volatility)
    if (!Number.isFinite(value) || value < 0 || value > 100) return 'Volatility must be between 0% and 100%.'
    request.volatility = value / 100
  }
  return request
}
