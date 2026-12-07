import type { HoldingAnalysis } from '../lib/api'
import { formatCurrency, formatPercent, formatPrice, formatShares } from '../lib/format'

/** Holdings by weight, with an inline bar so the allocation reads at a glance. */
export function AllocationTable({ holdings }: { holdings: HoldingAnalysis[] }) {
  const sorted = [...holdings].sort((a, b) => b.weight - a.weight)
  const largest = sorted[0]?.weight ?? 1

  return (
    <section className="card">
      <h2>Allocation and per-holding risk</h2>
      <div className="table-scroll">
        <table className="data-table">
          <thead>
            <tr>
              <th scope="col">Ticker</th>
              <th scope="col" className="allocation__bar-cell">
                Weight
              </th>
              <th scope="col" className="num">
                Shares
              </th>
              <th scope="col" className="num">
                Price
              </th>
              <th scope="col" className="num">
                Value
              </th>
              <th scope="col" className="num">
                Return / yr
              </th>
              <th scope="col" className="num">
                Volatility
              </th>
            </tr>
          </thead>
          <tbody>
            {sorted.map((h) => (
              <tr key={h.symbol}>
                <th scope="row">{h.symbol}</th>
                <td className="allocation__bar-cell">
                  <div className="allocation__bar">
                    <span
                      className="allocation__fill"
                      style={{ width: `calc((100% - 56px) * ${h.weight / largest})` }}
                      aria-hidden="true"
                    />
                    <span className="allocation__label">{formatPercent(h.weight)}</span>
                  </div>
                </td>
                <td className="num">{formatShares(h.shares)}</td>
                <td className="num">{formatPrice(h.price)}</td>
                <td className="num">{formatCurrency(h.marketValue)}</td>
                <td className="num">{formatPercent(h.annualizedReturn, { signed: true })}</td>
                <td className="num">{formatPercent(h.annualizedVolatility)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
