import { categories, durations, outcomes } from '../types/habit.ts'
import type { Collection, DayTile, GoalWorld, Island, SavedState } from '../types/habit.ts'
import { dimensions, nextDay } from './worlds.ts'

function check(value: unknown, message: string): asserts value {
  if (!value) throw new Error(message)
}

function record(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value)
}

function valid<T extends string>(values: readonly T[], value: unknown): value is T {
  return values.some((v) => v === value)
}

function line(text: unknown, max: number): text is string {
  return typeof text === 'string' && text.length <= max && !/[\r\n\u2028\u2029]/.test(text)
}

function calendarDay(value: unknown): value is string {
  return (
    typeof value === 'string' &&
    /^\d{4}-\d\d-\d\d$/.test(value) &&
    Number.isFinite(Date.parse(value)) &&
    new Date(value).toISOString().startsWith(value)
  )
}

function readTile(raw: unknown, index: number): DayTile {
  check(record(raw) && raw.index === index && line(raw.note, 120), 'Invalid tile or note.')
  const { status, date, note } = raw
  check(valid([...outcomes, 'unlogged'] as const, status), 'Invalid tile status.')
  if (status === 'unlogged') {
    check(date === null, 'Unlogged tiles must have no date.')
    return { index, status, date, note }
  }
  check(calendarDay(date), 'Invalid check-in date.')
  return { index, status, date, note }
}

function readWorld(raw: unknown): GoalWorld {
  check(record(raw), 'Invalid world.')
  const { id, title, category, durationType, activeIslandIndex, createdAt, islands, reminderTime } = raw
  check(
    reminderTime === undefined ||
      (typeof reminderTime === 'string' && /^([01]\d|2[0-3]):[0-5]\d$/.test(reminderTime)),
    'Invalid daily reminder time.',
  )
  check(line(id, 128) && id.trim() && line(title, 80) && title.trim(), 'Invalid goal title or ID.')
  check(valid(categories, category) && valid(durations, durationType), 'Unknown category or duration.')
  check(
    typeof createdAt === 'string' &&
      calendarDay(createdAt.slice(0, 10)) &&
      /^\d{4}-\d\d-\d\dT/.test(createdAt) &&
      Number.isFinite(Date.parse(createdAt)),
    'Invalid creation date.',
  )
  check(
    Array.isArray(islands) &&
      (durationType === 'endless' ? islands.length >= 1 : islands.length === (durationType === '1y' ? 4 : 1)),
    'Incorrect island count.',
  )
  const [cols, rows] = dimensions[durationType]
  let locked = false
  const parsed = islands.map((island: unknown, index): Island => {
    check(
      record(island) &&
        island.index === index &&
        line(island.seasonLabel, 40) &&
        island.seasonLabel.trim() &&
        island.cols === cols &&
        island.rows === rows &&
        Array.isArray(island.tiles) &&
        island.tiles.length === cols * rows,
      'Invalid island layout.',
    )
    const tiles = island.tiles.map(readTile)
    check(!locked || tiles.every((t) => t.status === 'unlogged'), 'Locked island contains check-ins.')
    const result = { index, cols, rows, seasonLabel: island.seasonLabel, tiles }
    locked = nextDay(result) !== -1
    check(
      durationType !== 'endless' || locked === (index === islands.length - 1),
      'Invalid endless progression.',
    )
    return result
  })
  check(
    typeof activeIslandIndex === 'number' &&
      Number.isInteger(activeIslandIndex) &&
      parsed[activeIslandIndex] &&
      (!activeIslandIndex || nextDay(parsed[activeIslandIndex - 1]) === -1),
    'Invalid active island.',
  )
  return {
    id,
    title,
    category,
    durationType,
    activeIslandIndex,
    createdAt,
    islands: parsed,
    ...(reminderTime && { reminderTime }),
  }
}

function collection(raw: unknown): Collection {
  check(record(raw) && Array.isArray(raw.worlds), 'Expected a HabitIsle worlds backup.')
  const worlds = raw.worlds.map(readWorld)
  const ids = new Set(worlds.map((w) => w.id))
  check(ids.size === worlds.length, 'Duplicate goal IDs.')
  const activeId = raw.activeId
  check(
    (activeId === null && !worlds.length) || (typeof activeId === 'string' && ids.has(activeId)),
    'Invalid active goal.',
  )
  return { worlds, activeId }
}

function parse(json: string): unknown {
  try {
    return JSON.parse(json)
  } catch {
    throw new Error('This file is not valid JSON.')
  }
}

export function readBackup(json: string): Collection {
  const raw = parse(json)
  check(record(raw) && raw.version === 1, 'Expected a HabitIsle v1 backup.')
  return collection(raw)
}

export function readSaved(json: string): SavedState {
  const raw = parse(json)
  check(record(raw) && typeof raw.audio === 'boolean', 'Invalid saved settings.')
  return {
    personal: collection(raw.personal),
    demo: raw.demo === null ? null : collection(raw.demo),
    audio: raw.audio,
  }
}
