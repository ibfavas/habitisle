import { useState } from 'react'
import { Share2, ArrowRight, CloudRain, MoonStar, NotebookPen, Sprout, SunDim, Trees } from 'lucide-react'
import { outcomes } from '../types/habit.ts'
import type { GoalWorld, Island, Outcome, Status } from '../types/habit.ts'
import { useHabitStore } from '../store/useHabitStore.ts'
import { nextDay } from '../store/worlds.ts'

const icons = { thriving: Trees, partial: SunDim, rest: MoonStar, missed: CloudRain }
export function Outcomes({ onPick, value }: { onPick: (status: Outcome) => void; value?: Status }) {
  return (
    <div className="grid grid-cols-4 gap-2">
      {outcomes.map((outcome) => {
        const Icon = icons[outcome]
        return (
          <button
            key={outcome}
            aria-pressed={value === undefined ? undefined : outcome === value}
            className={`outcome ${outcome}`}
            onClick={() => onPick(outcome)}
          >
            <Icon size={24} />
            {outcome}
          </button>
        )
      })}
    </div>
  )
}

export function Note({ value, onChange }: { value: string; onChange: (note: string) => void }) {
  return (
    <input
      aria-label="Daily reflection"
      maxLength={120}
      value={value}
      placeholder="Optional note for today..."
      onChange={(e) => onChange(e.target.value)}
    />
  )
}

export function CheckInDock({
  world,
  island,
  share,
}: {
  world: GoalWorld
  island: Island
  share: () => void
}) {
  const [note, setNote] = useState('')
  const [showNote, setShowNote] = useState(false)
  const { log, select } = useHabitStore()
  const next = nextDay(island)
  if (next < 0)
    return (
      <section className="dock text-center">
        <div className="flex items-center justify-between gap-1">
          <strong className="flex gap-2 justify-center items-center text-sm">
            <Sprout className="text-emerald-300" />
            Island Complete · Explore Mode
          </strong>
          <button aria-label="Share completed island" onClick={share} className="icon-button shrink-0">
            <Share2 />
          </button>
        </div>
        {world.islands[island.index + 1] && (
          <button className="primary mt-4" onClick={() => select(world.id, island.index + 1)}>
            Travel to Next Island
            <ArrowRight size={18} />
          </button>
        )}
      </section>
    )
  return (
    <section className="dock">
      <div className="flex items-center justify-between gap-2 mb-3">
        <h2 aria-live="polite">Log Day {next + 1}</h2>
        <button className="add-note" aria-expanded={showNote} onClick={() => setShowNote(!showNote)}>
          <NotebookPen size={16} />
          {showNote ? 'Hide note' : note ? 'Edit note' : 'Add note'}
        </button>
      </div>
      {showNote && (
        <div className="mb-3">
          <Note value={note} onChange={setNote} />
        </div>
      )}
      <Outcomes
        onPick={(status) => {
          log(next, status, note)
          setNote('')
          setShowNote(false)
        }}
      />
    </section>
  )
}
