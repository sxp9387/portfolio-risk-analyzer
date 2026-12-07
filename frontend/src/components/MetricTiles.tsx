import type { PortfolioAnalysis } from '../lib/api'
import { formatCurrency, formatPercent, formatRatio } from '../lib/format'

export function MetricTiles({ analysis }: { analysis: PortfolioAnalysis }) {
  const { metrics } = analysis
  const years = (analysis.weeksOfHistory - 1) / 52
  const tiles = [
    { label: 'Market value', value: formatCurrency(analysis.totalValue), note: `as of the latest weekly close` },
    {
      label: 'Annualized return',
      value: formatPercent(metrics.annualizedReturn, { signed: true }),
      note: `compound, over ${years.toFixed(1)} years`,
    },
    { label: 'Volatility', value: formatPercent(metrics.annualizedVolatility), note: 'annualized std. dev.' },
    {
      label: 'Sharpe ratio',
      value: formatRatio(metrics.sharpeRatio),
      note: `vs. ${formatPercent(metrics.riskFreeRate)} risk-free`,
    },
    { label: 'Max drawdown', value: formatPercent(metrics.maxDrawdown), note: 'worst peak-to-trough fall' },
  ]

  return (
    <dl className="tiles">
      {tiles.map((tile) => (
        <div className="tile" key={tile.label}>
          <dt>{tile.label}</dt>
          <dd className="tile__value">{tile.value}</dd>
          <dd className="tile__note">{tile.note}</dd>
        </div>
      ))}
    </dl>
  )
}
