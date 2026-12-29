import type { Island, Point, Scene, View } from '../types/habit.ts'
import { health } from '../store/worlds.ts'
import { fromScreen, home, neighbors, project, tileAt, toScreen, zoomAt } from './isoMath.ts'
import { coverArt } from './cover.ts'
import { landscape } from './landscape.ts'
import { oval, glow, layer, path } from './paint.ts'
import { seededRandom } from './seededRandom.ts'
import { details, detailSeeds, drawTerrain, microTerrain } from './terrain.ts'

export function drawPreview(canvas: HTMLCanvasElement, scene: Scene) {
  const { world, island } = scene
  const { width, height } = canvas
  const context = canvas.getContext('2d')!
  context.clearRect(0, 0, width, height)
  drawTerrain(
    context,
    world,
    island,
    {
      width,
      height,
      scale: width / ((island.cols + island.rows) * 27),
      center: { x: width / 2, y: height * 0.53 },
    },
    home(),
    false,
  )
}

export class IsoRenderer {
  private canvas: HTMLCanvasElement
  private stage: HTMLElement
  private context: CanvasRenderingContext2D
  private viewport: CanvasRenderingContext2D
  private effectScale = 1
  private cache?: { canvas: HTMLCanvasElement; scale: number }
  private accents: ReturnType<typeof detailSeeds> = []
  private focused?: number
  private visible: ReturnType<typeof detailSeeds> = []
  private paintedMood = -1
  private scene: Scene | null = null
  private camera = home()
  private velocity: Point = { x: 0, y: 0 }
  private view!: View
  private dpr = 1
  private frame = 0
  private last = 0
  private dirty = true
  private sky!: HTMLCanvasElement
  private storm!: HTMLCanvasElement
  private cover?: HTMLCanvasElement
  private mood = 1
  private target = 1
  private light = layer(42, 42)
  private mist = layer(96, 96)
  private haze: (Point & { dense: boolean })[] = []
  private reduced = matchMedia('(prefers-reduced-motion: reduce)')
  private observer: ResizeObserver
  private onMove: (away: boolean) => void
  private away = false
  private rng = seededRandom('drift', 0, 1)
  private motes = Array.from({ length: 130 }, () => ({ x: this.rng(), y: this.rng(), speed: this.rng() }))

  constructor(
    canvas: HTMLCanvasElement,
    effects: HTMLCanvasElement,
    stage: HTMLElement,
    onMove: (away: boolean) => void,
  ) {
    glow(this.mist, 48, 48, 48, '#291e36a0')
    this.canvas = canvas
    this.stage = stage
    this.viewport = canvas.getContext('2d', { alpha: false })!
    this.context = effects.getContext('2d')!
    this.onMove = onMove
    this.observer = new ResizeObserver(this.resize)
    this.observer.observe(stage)
    this.observer.observe(canvas)
    this.frame = requestAnimationFrame(this.tick)
  }

  pause(paused: boolean) {
    if (paused) {
      cancelAnimationFrame(this.frame)
      this.frame = 0
      this.stop()
    } else if (!this.frame) {
      this.frame = requestAnimationFrame(this.tick)
    }
  }

  destroy() {
    cancelAnimationFrame(this.frame)
    this.observer.disconnect()
  }

  update(scene: Scene | null) {
    const changed =
      this.scene?.world.id !== scene?.world.id || this.scene?.island.index !== scene?.island.index
    if (
      scene?.island !== this.scene?.island ||
      scene?.world.category !== this.scene?.world.category ||
      changed
    ) {
      this.cache = undefined
      this.accents = scene ? detailSeeds(scene.world, scene.island) : []
    }
    this.scene = scene
    this.target = scene ? health(scene.island) : 1
    if (changed) this.mood = this.target
    this.haze = scene
      ? scene.island.tiles
          .filter((t) => t.status === 'missed')
          .map((t) => ({
            ...project(scene.island, t.index),
            dense:
              neighbors(scene.island, t.index).filter((i) => scene.island.tiles[i].status === 'missed')
                .length >= 2,
          }))
      : []
    if (changed || !this.view) {
      this.reset()
      this.resize()
    }
    this.dirty = true
  }

  private resize = () => {
    const { width, height, left, top } = this.canvas.getBoundingClientRect()
    const bounds = this.stage.getBoundingClientRect()
    const center = { x: bounds.left - left + bounds.width / 2, y: bounds.top - top + bounds.height * 0.54 }
    this.dpr = window.devicePixelRatio || 1
    const w = Math.round(width * this.dpr),
      h = Math.round(height * this.dpr)
    if (!w || !h) return
    this.canvas.width = w
    this.canvas.height = h
    // Preserve native resolution on the terrain. Limit fill cost on the transparent motion layer.
    this.effectScale = Math.min(this.dpr, 1.5)
    this.context.canvas.width = Math.round(width * this.effectScale)
    this.context.canvas.height = Math.round(height * this.effectScale)
    this.cache = undefined
    const count = this.scene ? this.scene.island.cols + this.scene.island.rows : 0
    const scale = count
      ? Math.min((bounds.width * 0.96) / (count * 24), bounds.height / (count * 13 + 60))
      : Math.min(bounds.width / 195, bounds.height / 175)
    this.view = { width, height, scale, center }
    const horizon = center.y - Math.min(32, bounds.height * 0.07)
    this.sky = landscape(width, height, horizon, this.dpr, false)
    this.storm = landscape(width, height, horizon, this.dpr, true)
    this.viewport.setTransform(this.dpr, 0, 0, this.dpr, 0, 0)
    if (this.focused !== undefined) this.focusTile(this.focused)
    this.dirty = true
  }

  private moved() {
    const { x, y, zoom } = this.camera
    const away = Math.abs(x) > 0.5 || Math.abs(y) > 0.5 || Math.abs(zoom - 1) > 0.001
    if (away !== this.away) this.onMove(away)
    this.away = away
    this.dirty = true
  }

  stop() {
    this.velocity = { x: 0, y: 0 }
  }

  focusTile(index: number) {
    if (!this.scene || !this.view) return
    this.stop()
    this.focused = index
    const p = project(this.scene.island, index)
    const zoom = 3
    this.camera = { zoom, x: -p.x * this.view.scale * zoom, y: -p.y * this.view.scale * zoom }
    this.moved()
  }

  reset() {
    this.focused = undefined
    this.camera = home()
    this.stop()
    this.moved()
  }

  pan(dx: number, dy: number) {
    this.focused = undefined
    this.camera.x += dx
    this.camera.y += dy
    this.moved()
  }

  fling(velocity: Point) {
    if (!this.reduced.matches) this.velocity = velocity
  }

  zoom(point: Point, factor: number) {
    this.stop()
    this.focused = undefined
    zoomAt(this.camera, this.view, point, this.camera.zoom * factor)
    this.moved()
  }

  hit(point: Point) {
    return this.scene ? tileAt(this.scene.island, point, this.view, this.camera) : -1
  }

  private tick = (now: number) => {
    if (this.dpr !== window.devicePixelRatio) this.resize()
    const dt = Math.min(42, now - this.last)
    this.last = now
    const { x, y } = this.velocity
    if (Math.abs(x) + Math.abs(y) > 0.01) {
      this.pan(x * dt, y * dt)
      const drag = Math.exp(-dt / 105)
      this.velocity = { x: x * drag, y: y * drag }
    }
    const quiet = this.reduced.matches
    if (this.view && (this.dirty || !quiet)) {
      this.mood = quiet ? this.target : this.mood + (this.target - this.mood) * (1 - Math.exp(-dt / 490))
      this.draw(quiet ? 0 : now)
    }
    this.frame = requestAnimationFrame(this.tick)
  }

  // Cache in island space. Pan and pinch only sample the visible source rectangle.
  private drawIsland(island: Island, origin: Point, k: number) {
    if (!this.cache) {
      const extent = island.cols + island.rows
      const width = extent * 24 + 84,
        height = extent * 13 + 108
      const scale = Math.min(this.view.scale * this.dpr * 4, 3100 / width)
      const ctx = layer(width * scale, height * scale)
      ctx.scale(scale, scale)
      drawTerrain(
        ctx,
        this.scene!.world,
        island,
        { scale: 1, width, height, center: { x: width / 2, y: height / 2 } },
        home(),
        true,
      )
      this.cache = { canvas: ctx.canvas, scale }
    }
    const { canvas, scale } = this.cache
    const ratio = scale / k
    const { width, height } = this.view
    this.viewport.drawImage(
      canvas,
      canvas.width / 2 - origin.x * ratio,
      canvas.height / 2 - origin.y * ratio,
      width * ratio,
      height * ratio,
      0,
      0,
      width,
      height,
    )
  }

  private draw(now: number) {
    const c = this.context
    const { width, height, scale, center } = this.view
    const k = scale * this.camera.zoom
    c.setTransform(this.effectScale, 0, 0, this.effectScale, 0, 0)
    const t = now * 0.001
    const origin = toScreen({ x: 0, y: 0 }, this.view, this.camera)
    const f = Math.min(1, Math.max(0, (this.camera.zoom - 1.8) / 1.1))
    const lod = f * f * (3 - 2 * f)
    if (this.dirty || Math.abs(this.paintedMood - this.mood) > 0.02) {
      const v = this.viewport
      if (this.paintedMood !== this.mood) {
        const tint = (bright: number, overcast: number) =>
          Math.round(overcast + (bright - overcast) * this.mood).toString(16)
        const color = '#' + tint(228, 178) + tint(255, 174) + tint(130, 201)
        this.light.clearRect(0, 0, 42, 42)
        glow(this.light, 21, 21, 21, color + '70')
        oval(this.light, color, 21, 21, 3.54)
      }
      this.paintedMood = this.mood
      v.drawImage(this.sky, 0, 0, width, height)
      v.globalAlpha = 1 - this.mood
      v.drawImage(this.storm, 0, 0, width, height)
      v.globalAlpha = 1
      if (this.scene) {
        this.drawIsland(this.scene.island, origin, k)
        const min = fromScreen({ x: 0, y: 0 }, this.view, this.camera),
          max = fromScreen({ x: width, y: height }, this.view, this.camera)
        this.visible = this.accents.filter(
          (p) => p.x + 22 >= min.x && p.x - 22 <= max.x && p.y + 14 >= min.y && p.y - 30 <= max.y,
        )
        v.save()
        v.translate(origin.x, origin.y)
        v.scale(k, k)
        microTerrain(v, this.visible, lod)
        v.restore()
      } else {
        this.cover ??= coverArt()
        v.drawImage(this.cover, center.x - 112 * k, center.y - 101 * k, 224 * k, 178 * k)
      }
    }
    c.clearRect(0, 0, width, height)
    for (let i = 0; i < 48; i++) {
      const m = this.motes[i]
      const x = (width * m.x + t * (2 + m.speed * 6)) % width,
        y = center.y + height * m.y * 0.36
      if (
        Math.abs(x - origin.x) + 1.75 * Math.abs(y - origin.y) <
        k * (this.scene ? (this.scene.island.cols + this.scene.island.rows) * 12 + 30 : 120)
      )
        continue
      c.globalAlpha = (0.22 + 0.19 * Math.sin(t * 1.5 + 35 * m.y)) * (1 - m.y) ** 2
      oval(c, this.mood > 0.5 ? '#83eeee' : '#999bb9', x, y, 1 + m.speed * 8, 0.54)
    }
    c.globalAlpha = 1
    if (this.scene) {
      const { island, wave } = this.scene
      const progress = wave && now > 0 ? (now - wave.start) / 1600 : 2
      c.save()
      c.translate(origin.x, origin.y)
      c.scale(k, k)
      details(c, this.visible, t, lod)
      if (this.focused !== undefined) {
        const p = project(island, this.focused)
        glow(c, p.x, p.y, 16, '#fff2a268')
        c.beginPath()
        c.ellipse(p.x, p.y, 16, 8, 0, 0, Math.PI * 2)
        c.strokeStyle = '#fff6af'
        c.lineWidth = 0.88
        c.stroke()
      }
      const lift = progress >= 0 && progress < 1 ? Math.sin(progress * Math.PI) : 0
      for (const [i, p] of this.haze.entries()) {
        const r = p.dense ? 25 : 12
        c.globalAlpha = p.dense ? 0.62 : 0.5
        for (let j = 0; j < 2; j++) {
          const a = t * 0.58 + i + j * 2
          c.drawImage(
            this.mist.canvas,
            p.x + Math.sin(a) * 11 - r,
            p.y - 4 + Math.cos(a) * 3 - lift * 22 - r * 0.72,
            r * 2,
            r * 1.44,
          )
        }
      }
      c.globalAlpha = 1
      if (wave && progress >= 0 && progress <= 1) {
        const point = project(island, wave.tile)
        const r = progress * (island.rows + island.cols) * 17
        c.globalAlpha = lift
        glow(c, point.x, point.y, 40 + r * 0.4, '#faee7d99')
        c.strokeStyle = '#eaff86'
        c.lineWidth = 2
        c.beginPath()
        c.ellipse(point.x, point.y, r, r * 0.57, 0, 0, Math.PI * 2)
        c.stroke()
        c.strokeStyle = '#6cffbc55'
        c.lineWidth = 10
        c.stroke()
        for (const m of this.motes) {
          const x = point.x + (m.x - 0.5) * r * 2,
            y = point.y + (((m.y + progress * 2) % 1) - 0.55) * r
          oval(c, '#dffff2', x, y, 0.28, 1.5 + m.speed * 3, 0.08)
        }
      }
      c.restore()
    } else {
      c.save()
      c.translate(center.x, center.y)
      c.scale(k, k)
      for (let i = 0; i < 14; i++) {
        const d = (t * 1.4 + i * 0.283) % 1
        path(c, '#eaffff99', `M${11 + i * 0.89} ${42 + d * 16 - i * 0.22}q0 2 -.25 ${2 + (i % 4)}`, 0.55)
      }
      for (let i = 0; i < 9; i++) {
        const d = (t * 0.28 + i / 9) % 1
        c.globalAlpha = (1 - d) * 0.38
        glow(c, 10 + 12 * d + Math.sin(d * 9) * 3, -74 - d * 20, 4 + 6 * d, '#dee9ffb3')
      }
      c.restore()
    }
    this.dirty = false
    for (let i = 0; i < 23; i++) {
      const m = this.motes[i]
      const x = center.x + (m.x - 0.5) * Math.min(width, 610) + Math.sin(t * 0.6 + i) * 10
      const y = center.y + (m.y - 0.5) * Math.min(height * 0.5, 405) + Math.cos(t * 0.55 + i) * 13
      c.globalAlpha = Math.max(0, 0.28 + 0.66 * Math.sin(t * (0.7 + m.speed) + i * 18))
      if (c.globalAlpha > 0.01) c.drawImage(this.light.canvas, x - 7, y - 7, 14, 14)
    }
    c.globalAlpha = 1
  }
}
