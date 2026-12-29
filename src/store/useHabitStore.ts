import { create } from 'zustand'
import { storageAdapter } from '../storage/storageAdapter.ts'
import type { Collection, HabitStore, SavedState } from '../types/habit.ts'
import { localDate, makeIsland, makeWorld, nextDay, sampleWorlds, unlocked } from './worlds.ts'
import { readBackup, readSaved } from './validation.ts'

export const current = (state: SavedState) => state.demo ?? state.personal
const update = (state: SavedState, value: Collection) => (state.demo ? { demo: value } : { personal: value })

let writable = false
export const useHabitStore = create<HabitStore>((set, get) => ({
  personal: { worlds: [], activeId: null },
  demo: null,
  audio: false,
  ready: false,
  error: '',
  wave: null,
  async hydrate() {
    try {
      const data = await storageAdapter.read()
      if (data !== null) set(readSaved(data))
      writable = true
    } catch {
      set({
        error: 'Could not read your data. Saving is paused to protect it. Restore a backup in Settings.',
      })
    }
    set({ ready: true })
  },
  createGoal(title, category, duration, reminderTime) {
    title = title.trim()
    if (!title || title.length > 80 || /[\r\n\u2028\u2029]/.test(title))
      throw new Error('Enter a one-line goal title.')
    const world = makeWorld(title, category, duration, crypto.getRandomValues(new Uint32Array(4)).join('-'))
    if (reminderTime) world.reminderTime = reminderTime
    set({
      personal: { worlds: [...get().personal.worlds, world], activeId: world.id },
      demo: null,
      wave: null,
    })
  },
  setReminder(reminderTime) {
    const state = get()
    const { worlds, activeId } = current(state)
    set(
      update(state, {
        activeId,
        worlds: worlds.map((w) => {
          if (w.id !== activeId) return w
          const world = { ...w }
          if (reminderTime) world.reminderTime = reminderTime
          else delete world.reminderTime
          return world
        }),
      }),
    )
  },
  select(id, index) {
    const state = get()
    const { worlds } = current(state)
    const world = worlds.find((w) => w.id === id)
    if (!world || (index !== undefined && !unlocked(world, index))) return
    const selected = { ...world, activeIslandIndex: index ?? world.activeIslandIndex }
    set({
      ...update(state, { worlds: worlds.map((w) => (w === world ? selected : w)), activeId: id }),
      wave: null,
    })
  },
  log(index, status, note) {
    const state = get()
    const { worlds, activeId } = current(state)
    const world = worlds.find((w) => w.id === activeId)
    if (!world) return
    const island = world.islands[world.activeIslandIndex]
    const tile = island.tiles[index]
    if (!tile) return
    const tiles = island.tiles.slice()
    tiles[index] = {
      index,
      status,
      date: tile.date ?? localDate(),
      note: note
        .replace(/[\r\n\u2028\u2029]/g, ' ')
        .trim()
        .slice(0, 120),
    }
    const islands = world.islands.slice()
    islands[island.index] = { ...island, tiles }
    if (
      world.durationType === 'endless' &&
      island.index === islands.length - 1 &&
      nextDay(islands[island.index]) === -1
    ) {
      islands.push(makeIsland('endless', islands.length))
    }
    const previous = index ? tiles[index - 1] : islands[island.index - 1]?.tiles.at(-1)
    const restored = status === 'thriving' && tile.status !== status && previous?.status === 'missed'
    set({
      ...update(state, { activeId, worlds: worlds.map((w) => (w === world ? { ...w, islands } : w)) }),
      wave: restored
        ? { worldId: world.id, island: island.index, tile: index, start: performance.now() }
        : null,
    })
  },
  toggleDemo() {
    const demo = get().demo ? null : sampleWorlds()
    set({
      demo,
      wave: demo ? { worldId: demo.worlds[0].id, island: 0, tile: 25, start: performance.now() } : null,
    })
  },
  toggleAudio: () => set((state) => ({ audio: !state.audio })),
  exportWorlds: () => JSON.stringify({ version: 1, ...current(get()) }, null, 2),
  importWorlds(json) {
    const personal = readBackup(json)
    writable = true
    set({ personal, demo: null, wave: null, error: '' })
  },
}))

// Keep writes ordered even if a future native storage implementation is asynchronous.
let pending = Promise.resolve()
useHabitStore.subscribe(({ personal, demo, audio, ready }, prev) => {
  if (!ready || !writable || (prev.personal === personal && prev.demo === demo && prev.audio === audio))
    return
  pending = pending
    .then(() => storageAdapter.write(JSON.stringify({ personal, demo, audio })))
    .then(() => {
      if (useHabitStore.getState().error) useHabitStore.setState({ error: '' })
    })
    .catch(() =>
      useHabitStore.setState({ error: 'Changes are in memory only. Export a backup before closing.' }),
    )
})
