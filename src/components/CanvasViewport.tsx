import { useEffect, useRef, useState } from 'react'
import type { PointerEvent, RefObject } from 'react'
import { LocateFixed } from 'lucide-react'
import type { Point, Scene } from '../types/habit.ts'
import { IsoRenderer } from '../engine/isoRenderer.ts'

const distance = (a: Point, b: Point) => Math.hypot(a.x - b.x, a.y - b.y)
const midpoint = (a: Point, b: Point) => ({ x: (a.x + b.x) / 2, y: (a.y + b.y) / 2 })

export function CanvasViewport({
  scene,
  paused,
  target,
  stage,
  onInspect,
}: {
  target?: { tile: number }
  scene: Scene | null
  paused: boolean
  stage: RefObject<HTMLDivElement | null>
  onInspect: (index: number) => void
}) {
  const canvas = useRef<HTMLCanvasElement>(null)
  const effects = useRef<HTMLCanvasElement>(null)
  const renderer = useRef<IsoRenderer | null>(null)
  const [away, setAway] = useState(false)
  const contacts = useRef(new Map<number, Point>()).current
  const drag = useRef({ start: { x: 0, y: 0 }, moved: false, last: 0, velocity: { x: 0, y: 0 } })
  const pendingTap = useRef(-1)
  const active = !!scene

  useEffect(() => {
    const node = canvas.current!
    const engine = new IsoRenderer(node, effects.current!, stage.current!, setAway)
    renderer.current = engine
    function wheel(event: WheelEvent) {
      if (!active) return
      event.preventDefault()
      const rect = node.getBoundingClientRect()
      engine.zoom(
        { x: event.clientX - rect.left, y: event.clientY - rect.top },
        Math.exp(-event.deltaY * 0.0018),
      )
    }
    node.addEventListener('wheel', wheel, { passive: false })
    return () => {
      node.removeEventListener('wheel', wheel)
      contacts.clear()
      engine.destroy()
    }
  }, [stage, active, contacts])

  useEffect(() => renderer.current!.update(scene), [scene])
  useEffect(() => renderer.current!.pause(paused), [paused, active])

  useEffect(() => {
    if (target) renderer.current!.focusTile(target.tile)
  }, [target])

  function point(event: PointerEvent<HTMLCanvasElement>) {
    const rect = event.currentTarget.getBoundingClientRect()
    return { x: event.clientX - rect.left, y: event.clientY - rect.top }
  }
  function down(event: PointerEvent<HTMLCanvasElement>) {
    if (!active || event.button !== 0 || contacts.size >= 2) return
    pendingTap.current = -1
    renderer.current!.stop()
    event.currentTarget.setPointerCapture(event.pointerId)
    const p = point(event)
    contacts.set(event.pointerId, p)
    drag.current = { start: p, moved: contacts.size > 1, last: event.timeStamp, velocity: { x: 0, y: 0 } }
  }
  function move(event: PointerEvent<HTMLCanvasElement>) {
    const prev = contacts.get(event.pointerId)
    if (!prev) return
    const p = point(event),
      gesture = drag.current,
      engine = renderer.current!
    if (!gesture.moved && distance(gesture.start, p) <= 8) return
    gesture.moved = true
    const other = [...contacts.entries()].find(([id]) => id !== event.pointerId)?.[1]
    if (other) {
      const a = midpoint(prev, other),
        b = midpoint(p, other)
      engine.zoom(a, Math.max(1, distance(p, other)) / Math.max(1, distance(prev, other)))
      engine.pan(b.x - a.x, b.y - a.y)
    } else {
      const dx = p.x - prev.x,
        dy = p.y - prev.y
      engine.pan(dx, dy)
      const dt = Math.max(10, event.timeStamp - gesture.last)
      gesture.velocity = { x: (dx / dt) * 0.56, y: (dy / dt) * 0.56 }
    }
    gesture.last = event.timeStamp
    contacts.set(event.pointerId, p)
  }
  function up(event: PointerEvent<HTMLCanvasElement>) {
    if (!contacts.delete(event.pointerId) || contacts.size) return
    const gesture = drag.current,
      p = point(event)
    if (gesture.moved) {
      if (event.timeStamp - gesture.last < 65) renderer.current!.fling(gesture.velocity)
    } else if (distance(p, gesture.start) <= 8) {
      pendingTap.current = renderer.current!.hit(p)
    }
  }
  return (
    <>
      <canvas
        ref={canvas}
        aria-label={
          active
            ? 'Island map. Drag to pan, pinch or scroll to zoom.'
            : 'A cottage on a forest island under the stars'
        }
        className={active ? 'world interactive' : 'world'}
        onPointerDown={down}
        onPointerMove={move}
        onPointerUp={up}
        onPointerCancel={() => contacts.clear()}
        onClick={() => {
          // Wait for the synthetic touch click before mounting a dialog over the canvas.
          if (pendingTap.current >= 0) onInspect(pendingTap.current)
          pendingTap.current = -1
        }}
      />
      <canvas ref={effects} className="world pointer-events-none" aria-hidden />
      {scene && (
        <select
          aria-label="Inspect a day"
          value=""
          className="day-picker sr-only focus:not-sr-only"
          onChange={(event) => onInspect(Number(event.target.value))}
        >
          <option value="" disabled>
            Inspect a day
          </option>
          {scene.island.tiles.map((tile) => (
            <option key={tile.index} value={tile.index}>
              Day {tile.index + 1} · {tile.status}
            </option>
          ))}
        </select>
      )}
      {away && active && (
        <button className="reset float-button" onClick={() => renderer.current!.reset()}>
          <LocateFixed size={16} />
          Reset View
        </button>
      )}
    </>
  )
}
