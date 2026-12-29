import { createRoot } from 'react-dom/client'
import { useEffect, useRef, useState } from 'react'
import { Compass, LockKeyhole, MousePointer2, Plus, X } from 'lucide-react'
import type { Panel } from './types/habit.ts'
import { current, useHabitStore } from './store/useHabitStore.ts'
import { health } from './store/worlds.ts'
import { CanvasViewport } from './components/CanvasViewport.tsx'
import { GoalSwitcher, TopBar } from './components/TopBar.tsx'
import { InsightsModal } from './components/InsightsModal.tsx'
import { ShareModal } from './components/ShareModal.tsx'
import { NewGoalModal } from './components/NewGoalModal.tsx'
import { SettingsModal } from './components/SettingsModal.tsx'
import { CheckInDock } from './components/CheckInDock.tsx'
import { WorldAtlasModal } from './components/WorldAtlasModal.tsx'
import { TileInspectorSheet } from './components/TileInspectorSheet.tsx'
import { enableAudio, setMood, touchSound } from './audio/ambientAudio.ts'
import './styles.css'

function App() {
  const state = useHabitStore()
  const { worlds, activeId } = current(state)
  const world = worlds.find((w) => w.id === activeId)
  const island = world?.islands[world.activeIslandIndex]
  const [panel, setPanel] = useState<Panel>(null)
  const [target, setTarget] = useState<{ tile: number }>()
  const close = () => setPanel(null)
  const stage = useRef<HTMLDivElement>(null)
  const scene = world && island ? { world, island, wave: state.wave } : null
  useEffect(() => setMood(island ? health(island) : 1), [island])
  useEffect(() => {
    if (!state.audio || document.hidden) enableAudio(false)
    function interact() {
      if (state.audio && !document.hidden) enableAudio(true)
    }
    function visibility() {
      if (document.hidden) enableAudio(false)
      else interact()
    }
    document.addEventListener('visibilitychange', visibility)
    document.addEventListener('pointerdown', interact)
    document.addEventListener('keydown', interact)
    return () => {
      document.removeEventListener('visibilitychange', visibility)
      document.removeEventListener('pointerdown', interact)
      document.removeEventListener('keydown', interact)
    }
  }, [state.audio])
  if (!state.ready) return null
  return (
    <main
      onClick={(e) => {
        if (useHabitStore.getState().audio && (e.target as Element).closest('button')) {
          enableAudio(true)
          touchSound()
        }
      }}
    >
      <CanvasViewport
        paused={panel !== null}
        target={target}
        scene={scene}
        stage={stage}
        onInspect={setPanel}
      />
      <div className="shell">
        <TopBar world={world} open={setPanel} />
        {state.error && (
          <p role="alert" className="warning">
            {state.error}
          </p>
        )}
        <div className="stage" ref={stage}>
          {state.demo && (
            <button className="float-button demo" onClick={state.toggleDemo}>
              Demo Mode
              <X size={14} />
            </button>
          )}
        </div>
        {scene ? (
          <div className="controls">
            <p className="gesture-tip">
              <MousePointer2 size={14} />
              Tap a tile to explore · Drag to move
            </p>
            <CheckInDock
              share={() => setPanel('share')}
              key={scene.world.id + ':' + scene.island.index}
              world={scene.world}
              island={scene.island}
            />
          </div>
        ) : (
          <section className="welcome">
            <h1>Your island awaits</h1>
            <p>
              Turn your daily habits into a living island,
              <br />
              one check-in at a time.
            </p>
            <div className="grid gap-3 w-full">
              <button className="primary" onClick={() => setPanel('new')}>
                <Plus strokeWidth={2.6} size={21} />
                Create your first goal
              </button>
              <button className="secondary" onClick={state.toggleDemo}>
                <Compass size={20} />
                Try Demo Mode
              </button>
            </div>
            <small className="privacy">
              <LockKeyhole size={14} />
              Offline &amp; private · Saved on this device
            </small>
          </section>
        )}
      </div>
      {panel === 'insights' && world && (
        <InsightsModal
          world={world}
          close={close}
          jump={(index, tile) => {
            state.select(world.id, index)
            setTarget({ tile })
            close()
          }}
        />
      )}
      {panel === 'share' && scene && <ShareModal world={scene.world} island={scene.island} close={close} />}
      {panel === 'new' && <NewGoalModal close={close} />}
      {panel === 'settings' && <SettingsModal world={world} close={close} />}
      {panel === 'atlas' && <WorldAtlasModal close={close} />}
      {panel === 'goals' && <GoalSwitcher close={close} openNew={() => setPanel('new')} />}
      {typeof panel === 'number' && island && <TileInspectorSheet tile={island.tiles[panel]} close={close} />}
    </main>
  )
}

void useHabitStore.getState().hydrate()
createRoot(document.getElementById('root')!).render(<App />)
if (import.meta.env.PROD && 'serviceWorker' in navigator && !('Capacitor' in window)) {
  navigator.serviceWorker
    .register('./sw.js')
    .catch(() =>
      useHabitStore.setState({ error: 'Offline launch unavailable. Reload while connected to retry.' }),
    )
}
