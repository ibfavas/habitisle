import type { Category, Collection, Duration, GoalWorld, Island, Outcome } from '../types/habit.ts'

export const dimensions: Record<Duration, [number, number]> = {
  '30d': [5, 6],
  '60d': [6, 10],
  '90d': [9, 10],
  '1y': [9, 10],
  endless: [9, 10],
}

export function makeIsland(duration: Duration, index: number): Island {
  const [cols, rows] = dimensions[duration]
  const seasonal = duration === '1y' || duration === 'endless'
  return {
    index,
    cols,
    rows,
    seasonLabel: seasonal ? ['Spring', 'Summer', 'Autumn', 'Winter'][index % 4] : 'Island 1',
    tiles: Array.from({ length: cols * rows }, (_, index) => ({
      index,
      status: 'unlogged',
      note: '',
      date: null,
    })),
  }
}

export function makeWorld(title: string, category: Category, durationType: Duration, id: string): GoalWorld {
  return {
    id,
    title,
    category,
    durationType,
    createdAt: new Date().toISOString(),
    activeIslandIndex: 0,
    islands: Array.from({ length: durationType === '1y' ? 4 : 1 }, (_, i) => makeIsland(durationType, i)),
  }
}

export function localDate(date = new Date()) {
  return new Date(date.getTime() - date.getTimezoneOffset() * 60_000).toISOString().slice(0, 10)
}

export function nextDay(island: Island) {
  return island.tiles.findIndex((t) => t.status === 'unlogged')
}

export function unlocked(world: GoalWorld, index: number) {
  return !!world.islands[index] && (index === 0 || nextDay(world.islands[index - 1]) === -1)
}

export function health(island: Island) {
  let good = 0,
    missed = 0
  for (const tile of island.tiles) {
    if (tile.status === 'thriving' || tile.status === 'rest') good++
    if (tile.status === 'missed') missed++
  }
  return good + missed ? good / (good + missed) : 0.65
}

export function sampleWorlds(): Collection {
  const fitness = makeWorld('Morning walks', 'fitness', '30d', 'demo-walk')
  const focus = makeWorld('Deep work', 'focus', '1y', 'demo-focus')
  const walk: Record<number, [Outcome, string]> = {
    3: ['partial', 'A short loop before breakfast.'],
    6: ['rest', 'A slow Sunday.'],
    11: ['missed', 'Late meeting.'],
    12: ['missed', ''],
    13: ['missed', ''],
    14: ['thriving', 'Back on the trail, one step at a time.'],
    17: ['partial', 'Ten minutes in the rain.'],
    20: ['rest', 'Stretching instead.'],
    24: ['missed', 'A busy morning.'],
    25: ['thriving', 'Caught the sunrise!'],
  }
  for (const world of [fitness, focus]) {
    const count = world === fitness ? 26 : 124
    const date = new Date()
    date.setDate(date.getDate() - count)
    world.createdAt = date.toISOString()
    world.islands
      .flatMap((i) => i.tiles)
      .slice(0, count)
      .forEach((tile, i) => {
        const [status, note] =
          world === fitness
            ? (walk[i] ?? ['thriving', ''])
            : [
                i % 7 === 6 ? 'rest' : i % 19 === 4 ? 'missed' : i % 5 === 2 ? 'partial' : 'thriving',
                i % 11 === 0 ? 'Two focused sessions before lunch.' : '',
              ]
        Object.assign(tile, { status, note, date: localDate(date) })
        date.setDate(date.getDate() + 1)
      })
  }
  focus.activeIslandIndex = 1
  return { activeId: fitness.id, worlds: [fitness, focus] }
}
