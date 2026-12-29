import { LocateFixed } from 'lucide-react'
import { insights, journal } from '../store/insights.ts'
import { outcomes } from '../types/habit.ts'
import type { Close, GoalWorld } from '../types/habit.ts'
import { Modal } from './Modal.tsx'

export function InsightsModal({
  world,
  close,
  jump,
}: {
  world: GoalWorld
  close: Close
  jump: (island: number, tile: number) => void
}) {
  const stats = insights(world.islands)
  const entries = journal(world.islands)
  return (
    <Modal title="Insights & Journal" close={close}>
      <strong className="block truncate">{world.title}</strong>
      <small>
        {stats.logged} of {stats.total} days logged
      </small>
      <div className="stats">
        {[
          ['Completion', stats.completion + '%'],
          ['Current streak', stats.current],
          ['Best streak', stats.best],
          ['Comebacks', stats.comebacks],
        ].map(([name, value]) => (
          <div key={name}>
            <strong>{value}</strong>
            <small>{name}</small>
          </div>
        ))}
      </div>
      <div className="breakdown" aria-hidden>
        {outcomes.map((s) => (
          <span key={s} className={s} style={{ flex: stats.counts[s] }} />
        ))}
      </div>
      <div className="grid grid-cols-2 gap-1 my-3">
        {outcomes.map((s) => (
          <span key={s} className={s + ' tally'}>
            {s} <b>{stats.counts[s]}</b>
          </span>
        ))}
      </div>
      <small>
        Partial and rest days count toward streaks. A thriving day after a miss counts as a comeback.
      </small>
      <h3 className="mt-6 font-extrabold">Journal Timeline</h3>
      {!entries.length && <small>Add a note when you check in to start your journal.</small>}
      {entries.map(({ date, tile, island }) => (
        <button
          className="entry"
          key={island.index + '-' + tile.index}
          onClick={() => jump(island.index, tile.index)}
        >
          <span className="min-w-0">
            <small className="block">
              {new Date(date + 'T12:00').toLocaleDateString(undefined, { dateStyle: 'medium' })} ·{' '}
              {island.seasonLabel} · Day {tile.index + 1}
            </small>
            {tile.note}
          </span>
          <LocateFixed size={17} />
        </button>
      ))}
    </Modal>
  )
}
