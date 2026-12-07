import type { PortfolioAnalysis } from '../lib/api'
import { cellColor } from '../lib/correlation'

/**
 * Diverging heatmap: blue for moving together, orange for moving apart, neutral gray
 * near zero. The number is always printed in the text color, so color is never the
 * only way to read a cell.
 */
export function CorrelationMatrix({ correlations }: { correlations: PortfolioAnalysis['correlations'] }) {
  const { symbols, matrix } = correlations
  if (symbols.length < 2) return null

  return (
    <section className="card">
      <h2>Correlation of weekly returns</h2>
      <p className="card__hint">
        Closer to 1 means two holdings rise and fall together; lower values diversify more.
      </p>
      <div className="table-scroll">
        <table className="data-table correlation">
          <thead>
            <tr>
              <td />
              {symbols.map((s) => (
                <th scope="col" key={s} className="num">
                  {s}
                </th>
              ))}
            </tr>
          </thead>
          <tbody>
            {matrix.map((row, i) => (
              <tr key={symbols[i]}>
                <th scope="row">{symbols[i]}</th>
                {row.map((value, j) => (
                  <td
                    key={symbols[j]}
                    className="num correlation__cell"
                    style={{ background: cellColor(value) }}
                    title={`${symbols[i]} vs ${symbols[j]}: ${value === null ? 'undefined' : value.toFixed(2)}`}
                  >
                    {value === null ? '–' : value.toFixed(2)}
                  </td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}
