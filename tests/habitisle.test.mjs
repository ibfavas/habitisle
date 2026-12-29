import { insights, journal } from '../src/store/insights.ts'
import { test } from 'node:test'
import assert from 'node:assert/strict'
import { current, useHabitStore } from '../src/store/useHabitStore.ts'
import { storageAdapter } from '../src/storage/storageAdapter.ts'
import { readSaved } from '../src/store/validation.ts'
import { health, makeIsland, nextDay, sampleWorlds } from '../src/store/worlds.ts'
import { fromScreen, neighbors, project, tileAt, toScreen, zoomAt } from '../src/engine/isoMath.ts'
import { seededRandom } from '../src/engine/seededRandom.ts'

const store = useHabitStore.getState
const active = () => {
  const { worlds, activeId } = current(store())
  return worlds.find((w) => w.id === activeId)
}

test('exact inverse projection inside every tile and at all four edges after pan and zoom', () => {
  const view = { width: 390, height: 840, scale: 1.17, center: { x: 195, y: 370 } }
  for (const [duration, cols, rows] of [
    ['30d', 5, 6],
    ['60d', 6, 10],
    ['90d', 9, 10],
  ]) {
    const island = makeIsland(duration, 0)
    assert.deepEqual([island.cols, island.rows], [cols, rows])
    for (const zoom of [0.7, 1, 2.38, 4]) {
      const camera = { x: 58.52, y: -27.1, zoom }
      for (const tile of island.tiles) {
        const p = project(island, tile.index)
        for (const [dx, dy] of [
          [0, 0],
          [-23.9, 0],
          [23.9, 0],
          [0, -12.9],
          [0, 12.9],
        ]) {
          const screen = toScreen({ x: p.x + dx, y: p.y + dy }, view, camera)
          assert.equal(tileAt(island, screen, view, camera), tile.index)
        }
      }
      const origin = project(island, 0)
      assert.equal(
        tileAt(island, toScreen({ ...origin, y: origin.y - 13.1 }, view, camera), view, camera),
        -1,
      )
      const point = { x: 72, y: 192 }
      const before = fromScreen(point, view, camera)
      zoomAt(camera, view, point, 15)
      assert.equal(camera.zoom, 4)
      const after = toScreen(before, view, camera)
      assert.ok(Math.hypot(after.x - point.x, after.y - point.y) < 1e-8)
      zoomAt(camera, view, point, 0.1)
      assert.equal(camera.zoom, 0.7)
    }
  }
})

test('tile seeds are stable, and neighbors never wrap across rows', () => {
  const a = seededRandom('abc', 1, 2),
    b = seededRandom('abc', 1, 2),
    c = seededRandom('abc', 2, 2)
  for (let i = 0; i < 100; i++) {
    const value = a()
    assert.equal(value, b())
    assert.notEqual(value, c())
  }
  const island = makeIsland('30d', 0)
  assert.deepEqual(neighbors(island, 4), [9, 3])
  assert.deepEqual(neighbors(island, 6), [1, 11, 5, 7])
})

test('seasonal islands lock in order, dates survive edits, and restoration follows a missed day', () => {
  store().createGoal('Read', 'focus', '1y')
  const { id, islands } = active()
  assert.deepEqual(
    islands.map((i) => i.seasonLabel),
    ['Spring', 'Summer', 'Autumn', 'Winter'],
  )
  store().select(id, 1)
  assert.equal(active().activeIslandIndex, 0)
  store().log(0, 'missed', '')
  store().log(1, 'thriving', 'a'.repeat(130))
  assert.equal(store().wave.tile, 1)
  assert.equal(health(active().islands[0]), 0.5)
  const tile = active().islands[0].tiles[1]
  assert.equal(tile.note.length, 120)
  store().log(1, 'rest', 'a\nb')
  assert.equal(store().wave, null)
  assert.deepEqual(active().islands[0].tiles[1], { ...tile, status: 'rest', note: 'a b' })
  for (let i = 2; i < 90; i++) store().log(i, 'rest', '')
  assert.equal(nextDay(active().islands[0]), -1)
  store().select(id, 1)
  assert.equal(active().activeIslandIndex, 1)
  store().select(id, 3)
  assert.equal(active().activeIslandIndex, 1)
})

test('endless creates exactly one successor on completion, including out-of-order check-ins', () => {
  store().createGoal('Stretch', 'fitness', 'endless')
  store().log(89, 'rest', '')
  assert.equal(active().islands.length, 1)
  for (let i = 0; i < 89; i++) store().log(i, 'thriving', '')
  store().log(89, 'thriving', 'edit')
  assert.equal(active().islands.length, 2)
  store().select(active().id, 1)
  assert.equal(nextDay(active().islands[1]), 0)
  const backup = store().exportWorlds()
  store().importWorlds(backup)
  assert.deepEqual(JSON.parse(store().exportWorlds()), JSON.parse(backup))
})

test('demo is isolated and invalid imports are atomic', () => {
  const previous = store().personal
  store().toggleDemo()
  assert.equal(store().demo.worlds.length, 2)
  assert.equal(store().wave.tile, 25)
  assert.equal(nextDay(sampleWorlds().worlds[1].islands[0]), -1)
  store().log(26, 'partial', 'demo only')
  const before = store().exportWorlds()
  const corruptions = [
    (backup) => (backup.version = 2),
    (backup) => (backup.worlds[0].islands[0].tiles[0].date = '2026-02-30'),
    (backup) => (backup.worlds[0].islands[0].tiles[0].note = 'a'.repeat(121)),
    (backup) => (backup.worlds[0].islands[0].tiles[0].status = 'bad'),
    (backup) => (backup.worlds[1].activeIslandIndex = 3),
    (backup) => (backup.worlds[1].islands[0].cols = 8),
    (backup) => backup.worlds.push(backup.worlds[0]),
  ]
  for (const change of corruptions) {
    const backup = JSON.parse(before)
    change(backup)
    assert.throws(() => store().importWorlds(JSON.stringify(backup)))
    assert.equal(store().exportWorlds(), before)
  }
  store().toggleDemo()
  assert.equal(store().personal, previous)
})

test('asynchronous persistence cannot write older progress over a newer edit', async () => {
  const { promise, resolve } = Promise.withResolvers()
  let writes = 0
  storageAdapter.read = async () => null
  storageAdapter.write = async (json) => {
    await new Promise((resolve) => setTimeout(resolve, 2))
    if (++writes === 2) resolve(json)
  }
  await store().hydrate()
  store().createGoal('Walk', 'custom', '30d')
  store().log(0, 'rest', 'finished')
  assert.deepEqual(readSaved(await promise).personal, store().personal)
})

test('existing v1 worlds round-trip with reminders off, valid times persist and invalid times fail atomically', () => {
  const legacy = { version: 1, ...sampleWorlds() }
  store().importWorlds(JSON.stringify(legacy))
  assert.deepEqual(JSON.parse(store().exportWorlds()), legacy)
  store().setReminder('08:05')
  const backup = store().exportWorlds()
  store().importWorlds(backup)
  assert.equal(active().reminderTime, '08:05')
  assert.throws(() => store().importWorlds(backup.replace('08:05', '24:01')), /reminder time/)
  assert.equal(active().reminderTime, '08:05')
  store().setReminder()
  assert.deepEqual(JSON.parse(store().exportWorlds()), legacy)
})

test('insights cross seasons, respect missed days and gaps, and journal sorts newest dates first', () => {
  const { islands } = sampleWorlds().worlds[1]
  for (const tile of islands.flatMap((i) => i.tiles))
    Object.assign(tile, { status: 'unlogged', date: null, note: '' })
  const set = (season, i, status, date) =>
    Object.assign(islands[season].tiles[i], { date, status, note: 'day ' + i })
  set(0, 88, 'partial', '2026-01-02')
  set(0, 89, 'missed', '2026-01-04')
  set(1, 0, 'thriving', '2026-01-03')
  set(1, 1, 'rest', '2026-01-04')
  assert.deepEqual(insights(islands), {
    logged: 4,
    total: 360,
    completion: 1,
    current: 2,
    best: 2,
    comebacks: 1,
    counts: { thriving: 1, partial: 1, missed: 1, rest: 1 },
  })
  assert.deepEqual(
    journal(islands).map((e) => e.tile.index),
    [1, 89, 0, 88],
  )
  set(1, 4, 'thriving', '2026-01-05')
  assert.equal(insights(islands).current, 1)
})
