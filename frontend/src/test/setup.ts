import '@testing-library/jest-dom/vitest'
import { cleanup, configure } from '@testing-library/react'
import { afterEach } from 'vitest'

afterEach(cleanup)

// Cold starts (first run, CI runners) can take longer than the 1s default to load lazy chunks.
configure({ asyncUtilTimeout: 5000 })

// Recharts' ResponsiveContainer measures its parent, which jsdom cannot do.
class ResizeObserverStub {
  observe() {}
  unobserve() {}
  disconnect() {}
}
globalThis.ResizeObserver ??= ResizeObserverStub as unknown as typeof ResizeObserver
