import { test } from 'node:test'
import assert from 'node:assert/strict'
import { matched, median, rank, change, newVersions } from '../src/model.ts'

const ports = [
  { name: 'A', id: 'a', repo: 'user/a', score: 92, fps: 25, vram: 12, vendors: { AMD: { fps: 24 } } },
  { name: 'B', id: 'b', score: 85, fps: 20, vram: 10, vendors: { AMD: { fps: 28 } } },
  { name: 'C', id: 'c', score: 90, fps: 22, vram: 13, vendors: {} },
]
const names = (...args) => rank(ports, ...args).map((p) => p.name)
test('vendor FPS includes only measured vendors', () => {
  assert.deepEqual(names('AMD', 'fps', true, '', 0, 0), ['B', 'A'])
  assert.deepEqual(names('Все', 'score', true, '', 0, 0), ['A', 'C', 'B'])
  assert.deepEqual(names('Все', 'fps', false, '', 12, 20), ['B', 'A'])
  assert.deepEqual(names('Все', 'score', true, 'a', 0, 26), [])
})
test('per-machine medians filter optional fields independently', () => {
  const rows = [
    { id: 'a', gpu: 'GPU', cpu: 'CPU', ram: 32, fps: 20, low: null },
    { id: 'a', gpu: 'GPU', cpu: 'CPU', ram: 16, fps: 30, low: 12 },
  ]
  assert.equal(median([]), null)
  assert.equal(matched(ports, rows, 'GPU', '', '')[0].fps, 25)
  assert.equal(matched(ports, rows, 'GPU', '', '')[0].low, 12)
  assert.equal(matched(ports, rows, 'GPU', 'CPU', '32')[0].low, null)
  assert.equal(matched(ports, rows, 'GPU', 'other', '').length, 0)
})
test('alert only when a known version changes', () => {
  const d = { lab: { ports }, versions: { 'user/a': { version: 'v1' } } }
  const first = newVersions(d, {})
  assert.deepEqual(first.news, [])
  assert.deepEqual(newVersions(d, first.versions).news, [])
  d.versions['user/a'].version = 'v2'
  assert.deepEqual(newVersions(d, first.versions).news, ['A · v1 → v2'])
})
test('history never invents missing observations', () => {
  assert.equal(change([]), null)
  assert.equal(
    change([
      { at: 1, fps: 32 },
      { at: 2, fps: 30.1 },
    ]).delta,
    -1.9,
  )
})
