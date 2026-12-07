import { afterEach, describe, expect, it, vi } from 'vitest'
import { api, ApiError, toApiError } from './api'

afterEach(() => vi.unstubAllGlobals())

describe('api', () => {
  it('surfaces the problem-detail message and code', async () => {
    const response = new Response(JSON.stringify({ detail: 'Unknown symbol: XYZ', code: 'unknown_symbol' }), {
      status: 422,
    })
    const error = await toApiError(response)
    expect(error).toBeInstanceOf(ApiError)
    expect(error.message).toBe('Unknown symbol: XYZ')
    expect(error.code).toBe('unknown_symbol')
    expect(error.status).toBe(422)
  })

  it('falls back to a generic message when the body is not JSON', async () => {
    const error = await toApiError(new Response('<html>Bad gateway</html>', { status: 502 }))
    expect(error.message).toBe('Request failed with status 502')
  })

  it('sends JSON bodies and handles 204 responses', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(null, { status: 204 }))
    vi.stubGlobal('fetch', fetchMock)

    await expect(api.deletePortfolio('abc')).resolves.toBeUndefined()
    expect(fetchMock).toHaveBeenCalledWith('/api/portfolios/abc', { method: 'DELETE', headers: undefined })

    fetchMock.mockResolvedValue(Response.json({ id: '1', name: 'X', holdings: [] }))
    await api.saveHoldings('1', [{ symbol: 'VTI', shares: 1 }])
    expect(fetchMock).toHaveBeenLastCalledWith('/api/portfolios/1/holdings', {
      method: 'PUT',
      body: '{"holdings":[{"symbol":"VTI","shares":1}]}',
      headers: { 'Content-Type': 'application/json' },
    })
  })
})
