import { useState } from 'react'
import type { Holding } from '../lib/api'
import { holdingsToRows, rowsToHoldings, validateRows, type HoldingRow } from '../lib/holdings'

interface Props {
  holdings: Holding[]
  saving: boolean
  onSave: (holdings: Holding[]) => void
}

export function HoldingsEditor({ holdings, saving, onSave }: Props) {
  const [rows, setRows] = useState<HoldingRow[]>(() =>
    holdings.length > 0 ? holdingsToRows(holdings) : [{ key: 0, symbol: '', shares: '' }],
  )
  const [nextKey, setNextKey] = useState(() => Math.max(holdings.length, 1))
  const [showErrors, setShowErrors] = useState(false)

  const errors = validateRows(rows)
  const filled = rowsToHoldings(rows)

  function update(key: number, field: 'symbol' | 'shares', value: string) {
    setRows((current) => current.map((row) => (row.key === key ? { ...row, [field]: value } : row)))
  }

  function addRow() {
    setRows((current) => [...current, { key: nextKey, symbol: '', shares: '' }])
    setNextKey((k) => k + 1)
  }

  function removeRow(key: number) {
    setRows((current) => current.filter((row) => row.key !== key))
  }

  function submit(event: React.FormEvent) {
    event.preventDefault()
    setShowErrors(true)
    if (errors.size === 0 && filled.length > 0) {
      onSave(filled)
    }
  }

  return (
    <form className="card holdings" onSubmit={submit} noValidate>
      <h2>Holdings</h2>
      <div className="holdings__header" aria-hidden="true">
        <span>Ticker</span>
        <span>Shares</span>
      </div>
      {rows.map((row, index) => {
        const rowErrors = showErrors ? errors.get(row.key) : undefined
        return (
          <div className="holdings__row" key={row.key}>
            <input
              aria-label={`Ticker ${index + 1}`}
              value={row.symbol}
              placeholder="VTI"
              autoCapitalize="characters"
              spellCheck={false}
              aria-invalid={rowErrors?.symbol ? true : undefined}
              onChange={(e) => update(row.key, 'symbol', e.target.value)}
            />
            <input
              aria-label={`Shares ${index + 1}`}
              value={row.shares}
              placeholder="10"
              inputMode="decimal"
              aria-invalid={rowErrors?.shares ? true : undefined}
              onChange={(e) => update(row.key, 'shares', e.target.value)}
            />
            <button
              type="button"
              className="icon-button"
              aria-label={`Remove row ${index + 1}`}
              onClick={() => removeRow(row.key)}
              disabled={rows.length === 1}
            >
              ×
            </button>
            {rowErrors && (
              <p className="field-error" role="alert">
                {[rowErrors.symbol, rowErrors.shares].filter(Boolean).join('. ')}
              </p>
            )}
          </div>
        )
      })}
      {showErrors && filled.length === 0 && (
        <p className="field-error" role="alert">
          Add at least one holding.
        </p>
      )}
      <div className="holdings__actions">
        <button type="button" className="button button--secondary" onClick={addRow} disabled={rows.length >= 25}>
          Add holding
        </button>
        <button type="submit" className="button" disabled={saving}>
          {saving ? 'Saving…' : 'Save and analyze'}
        </button>
      </div>
    </form>
  )
}
