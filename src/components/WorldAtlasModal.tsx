import { useLayoutEffect, useRef } from 'react'
import { Check, LockKeyhole } from 'lucide-react'
import type { Close, GoalWorld, Island } from '../types/habit.ts'
import { current, useHabitStore } from '../store/useHabitStore.ts'
import { nextDay, unlocked } from '../store/worlds.ts'
import { drawPreview } from '../engine/isoRenderer.ts'
import { Modal } from './Modal.tsx'
import { durationLabels } from './NewGoalModal.tsx'

function Preview({ world, island }: { world: GoalWorld; island: Island }) {
  const canvas = useRef<HTMLCanvasElement>(null)
  useLayoutEffect(() => drawPreview(canvas.current!, { world, island, wave: null }), [world, island])
  return <canvas ref={canvas} aria-hidden width={300} height={210} className="w-full" />
}

export function WorldAtlasModal({ close }: { close: Close }) {
  const state = useHabitStore()
  const { worlds, activeId } = current(state)
  return (
    <Modal title="World Atlas" close={close}>
      <div className="grid gap-6">
        {worlds.map((world) => (
          <section key={world.id}>
            <strong className="block break-words">{world.title}</strong>
            <small className="capitalize">
              {world.category} · {durationLabels[world.durationType]} ·{' '}
              {world.islands.every((i) => nextDay(i) === -1) ? 'Complete' : 'Active'}
            </small>
            <div className="atlas mt-3">
              {world.islands.map((island) => {
                const locked = !unlocked(world, island.index)
                const count = island.tiles.filter((t) => t.status !== 'unlogged').length
                return (
                  <button
                    key={island.index}
                    disabled={locked}
                    aria-current={world.id === activeId && island.index === world.activeIslandIndex}
                    onClick={() => {
                      state.select(world.id, island.index)
                      close()
                    }}
                  >
                    <Preview world={world} island={island} />
                    <span className="flex justify-center gap-1 items-center">
                      {locked ? (
                        <LockKeyhole size={14} />
                      ) : count === island.tiles.length ? (
                        <Check size={14} />
                      ) : null}
                      {island.seasonLabel}
                      {world.durationType === 'endless' && ` · ${island.index + 1}`}
                    </span>
                    <small>{locked ? 'Locked' : `${count} / ${island.tiles.length} days`}</small>
                  </button>
                )
              })}
            </div>
          </section>
        ))}
      </div>
    </Modal>
  )
}
