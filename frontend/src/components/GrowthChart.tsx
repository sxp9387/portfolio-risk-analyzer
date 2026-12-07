import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { PortfolioAnalysis } from '../lib/api'
import { formatCompactCurrency, formatCurrency, formatDate, yearTicks } from '../lib/format'

const AXIS_TICK = { fill: 'var(--text-secondary)', fontSize: 12 }
const MARGIN = { top: 8, right: 16, bottom: 8, left: 8 }
const ACTIVE_DOT = { r: 5, stroke: 'var(--surface-1)', strokeWidth: 2 }

function formatYear(isoDate: string) {
  return isoDate.slice(0, 4)
}

interface TooltipProps {
  active?: boolean
  payload?: { payload: { date: string; value: number } }[]
}

function GrowthTooltip({ active, payload }: TooltipProps) {
  if (!active || !payload?.length) return null
  const point = payload[0].payload
  return (
    <div className="chart-tooltip">
      <div className="chart-tooltip__title">{formatDate(point.date)}</div>
      <div className="chart-tooltip__row">
        <span className="swatch swatch--line" style={{ background: 'var(--series-1)' }} />
        <span>Portfolio</span>
        <strong>{formatCurrency(point.value)}</strong>
      </div>
    </div>
  )
}

export default function GrowthChart({ analysis }: { analysis: PortfolioAnalysis }) {
  const data = analysis.growthOfTenThousand
  const last = data[data.length - 1]
  const ticks = yearTicks(data.map((d) => d.date))
  return (
    <section className="card">
      <h2>Growth of $10,000</h2>
      <p className="card__hint">
        Invested {formatDate(data[0].date)}, rebalanced weekly to today&apos;s weights: now{' '}
        <strong>{formatCurrency(last.value)}</strong>.
      </p>
      <div className="chart" role="img" aria-label={`Line chart of $10,000 growing to ${formatCurrency(last.value)}`}>
        <ResponsiveContainer width="100%" height={280}>
          <LineChart data={data} margin={MARGIN}>
            <CartesianGrid stroke="var(--grid)" vertical={false} />
            <XAxis
              dataKey="date"
              ticks={ticks.length >= 2 ? ticks : undefined}
              tickFormatter={ticks.length >= 2 ? formatYear : formatDate}
              tick={AXIS_TICK}
              stroke="var(--axis)"
              minTickGap={24}
            />
            <YAxis tickFormatter={formatCompactCurrency} tick={AXIS_TICK} stroke="var(--axis)" width={64} />
            <Tooltip content={<GrowthTooltip />} cursor={{ stroke: 'var(--axis)' }} />
            <Line
              type="monotone"
              dataKey="value"
              stroke="var(--series-1)"
              strokeWidth={2}
              dot={false}
              activeDot={ACTIVE_DOT}
              isAnimationActive={false}
            />
          </LineChart>
        </ResponsiveContainer>
      </div>
    </section>
  )
}
