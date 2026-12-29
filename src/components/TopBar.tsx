import { useLayoutEffect, useRef } from 'react'
import { BarChart3, Share2, Check, ChevronDown, Map, Plus, Settings, Volume2, VolumeX } from 'lucide-react'
import type { Close, GoalWorld, Panel } from '../types/habit.ts'
import { current, useHabitStore } from '../store/useHabitStore.ts'
import { nextDay } from '../store/worlds.ts'
import { logo } from '../engine/paint.ts'
import { Modal } from './Modal.tsx'

function progress(world: GoalWorld) {
  const island = world.islands[world.activeIslandIndex]
  const next = nextDay(island)
  const total = island.tiles.length
  return `${island.seasonLabel} · Day ${next < 0 ? total : next + 1} / ${total}`
}

function Brand() {
  const mark = useRef<HTMLCanvasElement>(null)
  useLayoutEffect(() => logo(mark.current!), [])
  return (
    <div className="brand">
      <canvas width="144" height="144" ref={mark} />
      HabitIsle
    </div>
  )
}

export function TopBar({ world, open }: { world?: GoalWorld; open: (panel: Panel) => void }) {
  const { audio, toggleAudio } = useHabitStore()
  return (
    <header className="top-bar">
      {world ? (
        <button
          className="switcher"
          onClick={() => open('goals')}
          aria-label={`Switch goal, ${world.title}, ${progress(world)}`}
        >
          <span className="flex items-center gap-1">
            <strong className="truncate">{world.title}</strong>
            <ChevronDown size={18} />
          </span>
          <span className="subtitle">{progress(world)}</span>
        </button>
      ) : (
        <Brand />
      )}
      <div className={world ? 'tools' : 'flex items-center gap-2'}>
        {world ? (
          <>
            <button
              className="icon-button"
              aria-label="Insights & Journal"
              title="Insights & Journal"
              onClick={() => open('insights')}
            >
              <BarChart3 />
            </button>
            <button className="icon-button" aria-label="Share" title="Share" onClick={() => open('share')}>
              <Share2 />
            </button>
            <button
              aria-label="New Goal"
              title="New Goal"
              className="icon-button"
              onClick={() => open('new')}
            >
              <Plus />
            </button>
            <button
              aria-label="World Atlas"
              title="World Atlas"
              className="icon-button"
              onClick={() => open('atlas')}
            >
              <Map />
            </button>
          </>
        ) : (
          <button
            aria-label="Ambient audio"
            aria-pressed={audio}
            className="icon-button"
            onClick={toggleAudio}
          >
            {audio ? <Volume2 /> : <VolumeX />}
          </button>
        )}
        <button
          aria-label="Settings"
          title="Settings"
          className="icon-button"
          onClick={() => open('settings')}
        >
          <Settings />
        </button>
      </div>
    </header>
  )
}

export function GoalSwitcher({ close, openNew }: { close: Close; openNew: Close }) {
  const state = useHabitStore()
  const { worlds, activeId } = current(state)
  return (
    <Modal title="Your goals" close={close} placement="dropdown">
      <div className="grid gap-2">
        {worlds.map((w) => (
          <button
            className="list-button"
            key={w.id}
            onClick={() => {
              state.select(w.id)
              close()
            }}
          >
            <span className="min-w-0">
              <strong className="block truncate">{w.title}</strong>
              <small>{progress(w)}</small>
            </span>
            {activeId === w.id && <Check className="text-emerald-300" />}
          </button>
        ))}
        <button className="primary mt-2" onClick={openNew}>
          <Plus />
          New Goal
        </button>
      </div>
    </Modal>
  )
}
