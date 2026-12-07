import { useState } from 'react'
import { Area, CartesianGrid, ComposedChart, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { Metrics, Projection, ProjectionRequest, YearBand } from '../lib/api'
import { formatCompactCurrency, formatCurrency, formatPercent } from '../lib/format'
import { INITIAL_FORM, parseProjectionForm, type FormState } from '../lib/projectionForm'

interface Props {
  metrics: Metrics
  projection: Projection | null
  running: boolean
  error: string | null
  onRun: (request: ProjectionRequest) => void
}

export function ProjectionPanel({ metrics, projection, running, error, onRun }: Props) {
  const [form, setForm] = useState<FormState>(INITIAL_FORM)
  const [formError, setFormError] = useState<string | null>(null)

  function submit(event: React.FormEvent) {
    event.preventDefault()
    const parsed = parseProjectionForm(form)
    if (typeof parsed === 'string') {
      setFormError(parsed)
      return
    }
    setFormError(null)
    onRun(parsed)
  }

  const field = (name: keyof FormState, label: string, hint?: string, placeholder?: string) => (
    <label className="field">
      <span className="field__label">{label}</span>
      <input
        name={name}
        value={form[name]}
        inputMode="decimal"
        placeholder={placeholder}
        onChange={(e) => setForm((f) => ({ ...f, [name]: e.target.value }))}
      />
      {hint && <span className="field__hint">{hint}</span>}
    </label>
  )

  return (
    <section className="card projection">
      <h2>Monte Carlo retirement projection</h2>
      <form className="projection__form" onSubmit={submit} noValidate>
        {field('years', 'Years to retirement')}
        {field('annualContribution', 'Added per year ($)')}
        {field('targetValue', 'Target balance ($)')}
        {field(
          'expectedReturn',
          'Expected return (%/yr)',
          'Blank uses this portfolio’s history',
          (metrics.expectedAnnualReturn * 100).toFixed(1),
        )}
        {field(
          'volatility',
          'Volatility (%/yr)',
          'Blank uses this portfolio’s history',
          (metrics.annualizedVolatility * 100).toFixed(1),
        )}
        <button type="submit" className="button" disabled={running}>
          {running ? 'Simulating…' : 'Run 5,000 simulations'}
        </button>
      </form>
      {(formError ?? error) && (
        <p className="field-error" role="alert">
          {formError ?? error}
        </p>
      )}
      {projection && <ProjectionResult projection={projection} />}
    </section>
  )
}

function ProjectionResult({ projection }: { projection: Projection }) {
  const last = projection.bands[projection.bands.length - 1]
  return (
    <div className="projection__result">
      <dl className="tiles tiles--compact">
        <div className="tile">
          <dt>Chance of reaching target</dt>
          <dd className="tile__value">{formatPercent(projection.probabilityOfReachingTarget, { digits: 0 })}</dd>
          <dd className="tile__note">of {projection.paths.toLocaleString('en-US')} simulated paths</dd>
        </div>
        <div className="tile">
          <dt>Median outcome</dt>
          <dd className="tile__value">{formatCurrency(last.p50)}</dd>
          <dd className="tile__note">in year {last.year}</dd>
        </div>
        <div className="tile">
          <dt>Bad case (10th percentile)</dt>
          <dd className="tile__value">{formatCurrency(last.p10)}</dd>
          <dd className="tile__note">9 in 10 paths end higher</dd>
        </div>
      </dl>
      <p className="card__hint">
        Assumes {formatPercent(projection.expectedReturn)} average yearly return and{' '}
        {formatPercent(projection.volatility)} volatility, in today&apos;s nominal dollars.
      </p>
      <FanChart bands={projection.bands} />
      <details className="table-toggle">
        <summary>Show yearly percentiles as a table</summary>
        <div className="table-scroll">
          <table className="data-table">
            <thead>
              <tr>
                <th scope="col">Year</th>
                <th scope="col" className="num">10th</th>
                <th scope="col" className="num">25th</th>
                <th scope="col" className="num">Median</th>
                <th scope="col" className="num">75th</th>
                <th scope="col" className="num">90th</th>
              </tr>
            </thead>
            <tbody>
              {projection.bands.map((b) => (
                <tr key={b.year}>
                  <th scope="row">{b.year}</th>
                  <td className="num">{formatCurrency(b.p10)}</td>
                  <td className="num">{formatCurrency(b.p25)}</td>
                  <td className="num">{formatCurrency(b.p50)}</td>
                  <td className="num">{formatCurrency(b.p75)}</td>
                  <td className="num">{formatCurrency(b.p90)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </div>
  )
}

const AXIS_TICK = { fill: 'var(--text-secondary)', fontSize: 12 }
const MARGIN = { top: 8, right: 16, bottom: 8, left: 8 }
const outerRange = (b: YearBand) => [b.p10, b.p90]
const innerRange = (b: YearBand) => [b.p25, b.p75]

function FanTooltip({ active, payload }: { active?: boolean; payload?: { payload: YearBand }[] }) {
  if (!active || !payload?.length) return null
  const b = payload[0].payload
  return (
    <div className="chart-tooltip">
      <div className="chart-tooltip__title">Year {b.year}</div>
      {(
        [
          ['90th percentile', b.p90],
          ['75th percentile', b.p75],
          ['Median', b.p50],
          ['25th percentile', b.p25],
          ['10th percentile', b.p10],
        ] as const
      ).map(([label, value]) => (
        <div className="chart-tooltip__row" key={label}>
          <span>{label}</span>
          <strong>{formatCurrency(value)}</strong>
        </div>
      ))}
    </div>
  )
}

function FanChart({ bands }: { bands: YearBand[] }) {
  return (
    <>
      <ul className="legend" aria-label="Legend">
        <li>
          <span className="swatch swatch--line" style={{ background: 'var(--series-1)' }} /> Median
        </li>
        <li>
          <span className="swatch" style={{ background: 'var(--band-inner)' }} /> 25th–75th percentile
        </li>
        <li>
          <span className="swatch" style={{ background: 'var(--band-outer)' }} /> 10th–90th percentile
        </li>
      </ul>
      <div className="chart" role="img" aria-label="Fan chart of projected portfolio value by year">
        <ResponsiveContainer width="100%" height={320}>
          <ComposedChart data={bands} margin={MARGIN}>
            <CartesianGrid stroke="var(--grid)" vertical={false} />
            <XAxis dataKey="year" tick={AXIS_TICK} stroke="var(--axis)" minTickGap={24} />
            <YAxis tickFormatter={formatCompactCurrency} tick={AXIS_TICK} stroke="var(--axis)" width={64} />
            <Tooltip content={<FanTooltip />} cursor={{ stroke: 'var(--axis)' }} />
            <Area dataKey={outerRange} fill="var(--band-outer)" fillOpacity={1} stroke="none" isAnimationActive={false} />
            <Area dataKey={innerRange} fill="var(--band-inner)" fillOpacity={1} stroke="none" isAnimationActive={false} />
            <Line
              dataKey="p50"
              stroke="var(--series-1)"
              strokeWidth={2}
              dot={false}
              activeDot={{ r: 5, stroke: 'var(--surface-1)', strokeWidth: 2 }}
              isAnimationActive={false}
            />
          </ComposedChart>
        </ResponsiveContainer>
      </div>
    </>
  )
}
