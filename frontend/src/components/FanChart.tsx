import { Area, CartesianGrid, ComposedChart, Line, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { YearBand } from '../lib/api'
import { formatCompactCurrency, formatCurrency } from '../lib/format'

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

export default function FanChart({ bands }: { bands: YearBand[] }) {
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
