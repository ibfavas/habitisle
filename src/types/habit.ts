export const categories = ['fitness', 'focus', 'mindfulness', 'custom'] as const
export const durations = ['30d', '60d', '90d', '1y', 'endless'] as const
export const outcomes = ['thriving', 'partial', 'rest', 'missed'] as const
export type Category = (typeof categories)[number]
export type Duration = (typeof durations)[number]
export type Outcome = (typeof outcomes)[number]
export type Status = Outcome | 'unlogged'

export interface DayTile {
  index: number
  date: string | null
  status: Status
  note: string
}

export interface Island {
  index: number
  seasonLabel: string
  cols: number
  rows: number
  tiles: DayTile[]
}

export interface GoalWorld {
  id: string
  title: string
  reminderTime?: string
  category: Category
  durationType: Duration
  createdAt: string
  activeIslandIndex: number
  islands: Island[]
}

export interface Collection {
  worlds: GoalWorld[]
  activeId: string | null
}

export interface SavedState {
  personal: Collection
  demo: Collection | null
  audio: boolean
}

export interface HabitStore extends SavedState {
  ready: boolean
  error: string
  wave: { worldId: string; island: number; tile: number; start: number } | null
  hydrate: () => Promise<void>
  createGoal: (title: string, category: Category, duration: Duration, reminderTime?: string) => void
  setReminder: (time?: string) => void
  select: (id: string, index?: number) => void
  log: (index: number, status: Outcome, note: string) => void
  toggleDemo: () => void
  toggleAudio: () => void
  exportWorlds: () => string
  importWorlds: (json: string) => void
}

export interface Point {
  x: number
  y: number
}
export interface Camera extends Point {
  zoom: number
}
export interface View {
  width: number
  height: number
  scale: number
  center: Point
}
export interface Scene {
  world: GoalWorld
  island: Island
  wave: HabitStore['wave']
}
export type Panel = 'new' | 'insights' | 'share' | 'atlas' | 'settings' | 'goals' | number | null
export type Close = () => void
