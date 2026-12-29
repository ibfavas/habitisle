import type { Island, Status } from '../types/habit.ts'

// Use tile order, like the restoration wave. Gaps interrupt a streak only once another day is logged.
export function insights(islands: Island[]) {
  const counts = { thriving: 0, partial: 0, missed: 0, rest: 0 }
  let logged = 0,
    total = 0,
    current = 0,
    best = 0,
    comebacks = 0
  let last: Status = 'unlogged'
  for (const island of islands) {
    total += island.tiles.length
    for (const { status } of island.tiles) {
      if (status !== 'unlogged') {
        counts[status]++
        logged++
        if (last === 'missed' && status === 'thriving') comebacks++
        current = status === 'missed' ? 0 : last === 'unlogged' ? 1 : current + 1
        best = Math.max(best, current)
      }
      last = status
    }
  }
  return {
    counts,
    logged,
    total,
    current,
    best,
    comebacks,
    completion: total ? Math.round((logged / total) * 100) : 0,
  }
}

export function journal(islands: Island[]) {
  return islands
    .flatMap((island) =>
      island.tiles.flatMap((tile) =>
        tile.date && tile.note.trim() ? [{ date: tile.date, tile, island }] : [],
      ),
    )
    .sort(
      (a, b) =>
        b.date.localeCompare(a.date) || b.island.index - a.island.index || b.tile.index - a.tile.index,
    )
}
