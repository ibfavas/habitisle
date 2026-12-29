import type { Camera, GoalWorld, Island, Point, View } from '../types/habit.ts'
import { nextDay } from '../store/worlds.ts'
import { neighbors, project, toScreen } from './isoMath.ts'
import { flower, glow, gradient, lamp, leaves, oval, path, rock, tree } from './paint.ts'
import type { Brush, Random } from './paint.ts'
import { seededRandom } from './seededRandom.ts'

const diamond = 'M-24 0L0 -13L24 0L0 13Z'
const grassColors = { thriving: '#53a45b', partial: '#969452', rest: '#87ad76', missed: '#82574e' }
const blooms = ['#fff7d6', '#ffb532', '#ff817a', '#ffd0e4']

function shore(c: Brush, island: Island, rng: Random) {
  const corners = [0, island.cols - 1, island.tiles.length - 1, island.tiles.length - island.cols].map(
    (i, n) => {
      const p = project(island, i)
      return { x: p.x + [0, 24, 0, -24][n], y: p.y + [-13, 0, 13, 0][n] }
    },
  )
  const rim = new Path2D()
  const edge: Point[] = []
  for (const [i, p] of corners.entries()) {
    const q = corners[(i + 1) % 4],
      count = Math.round(Math.abs(q.x - p.x) / 5)
    for (let j = 0; j < count; j++) {
      const x = p.x + ((q.x - p.x) * j) / count,
        y = p.y + ((q.y - p.y) * j) / count
      const dy = i === 1 || i === 2 ? 1 : -1
      const v = y + dy * (rng() * 2 + 1)
      if (!j && !i) rim.moveTo(x, v)
      else rim.lineTo(x, v)
      if (dy === 1) edge.push({ x, y })
    }
  }
  rim.closePath()
  c.save()
  c.translate(0, 16)
  path(c, '#51bacc24', rim, 17)
  path(c, '#7ee6dd40', rim, 8)
  path(c, '#123249', rim)
  c.restore()
  for (const p of edge) {
    oval(c, '#9df2e09c', p.x, p.y + 16 + rng() * 5, 1 + rng() * 6, 0.38)
    rock(c, p.x, p.y + 14, 4 + rng() * 4)
    oval(
      c,
      gradient(c, p.x - 4, p.y, p.x + 5, p.y + 8, '#738381', '#40525d', '#253348'),
      p.x,
      p.y + 5,
      4 + rng() * 3,
      8 + rng() * 4,
    )
  }
  path(c, '#162d40', rim, 2)
  path(c, gradient(c, 0, corners[0].y, 0, corners[2].y, '#394960', '#213248'), rim)
}

function bridge(c: Brush, p: Point, dir: number) {
  for (let i = 0; i < 11; i++) {
    const x = p.x + dir * (10 + i * 3),
      y = p.y + dir * (6 + i * 1.62)
    const d = `M${x - 7} ${y + 4}l14 -8`
    path(c, '#543730', d, 4)
    path(c, i % 2 ? '#c47a44' : '#e39c5b', d, 2.6)
    if (i % 4 === 2) lamp(c, x - 6, y + 3, 0.55)
  }
}

function dryGround(c: Brush, rng: Random) {
  for (let j = 0; j < 5; j++) {
    let x = (rng() - 0.5) * 12,
      y = (rng() - 0.5) * 4
    let d = `M${x} ${y}`
    for (let i = 0; i < 4; i++) {
      x += (j % 2 ? 1 : -1) * (1 + rng() * 2)
      y += (rng() - 0.5) * 4
      d += `L${x} ${y}`
    }
    path(c, '#e0a26e88', d, 1)
    path(c, '#412e34', d, 0.6)
  }
  for (let i = 0; i < 3; i++) rock(c, rng() * 21 - 11, rng() * 7 - 3, 1 + rng() * 2, true)
  path(c, '#452e30', 'M6 3Q5-3 2-8M5-1L9-5L8-7M4-4L.5-5M8-4L11-4', 0.77)
}

function observatory(c: Brush) {
  oval(c, '#27383e88', 2, 1, 11, 4)
  path(c, gradient(c, -8, 0, 8, 0, '#fff0b6', '#d98145', '#894735'), 'M-8-12H8V-1Q0 3-8-1Z')
  oval(c, gradient(c, -5, -20, 3, -10, '#fceba8', '#57bbc0', '#225265'), 0, -12, 8.5, 8)
  path(c, '#282e48', 'M-9-12Q0-8 9-12L9-9Q0-5-9-9Z')
  path(c, '#354256', 'M1-16L10-23', 3.8)
  path(c, '#ffb034', 'M8-24L11-20', 1.9)
  for (let i = -1; i < 2; i++) {
    oval(c, '#fff7b8', i * 5, -4, 1, 1.55)
    glow(c, i * 5, -4, 6, '#ffb849a0')
  }
}

function stream(c: Brush, river: Path2D) {
  for (const [color, width] of [
    ['#1245382b', 12],
    ['#30774d', 9],
    ['#84c584', 7.2],
    ['#a8e8bd', 6.1],
    ['#239eaa', 5.4],
    ['#38c7ce', 3.8],
    ['#87f4df', 1.5],
  ] as const)
    path(c, color, river, width)
}

export function drawTerrain(
  c: Brush,
  world: GoalWorld,
  island: Island,
  view: View,
  camera: Camera,
  interactive = false,
) {
  const k = view.scale * camera.zoom,
    origin = toScreen({ x: 0, y: 0 }, view, camera)
  const next = nextDay(island)
  const points = island.tiles.map((t) => project(island, t.index))
  const tiles = island.tiles
    .filter((t) => {
      const p = toScreen(points[t.index], view, camera)
      return (
        p.x + 42 * k >= 0 && p.x - 42 * k <= view.width && p.y + 32 * k >= 0 && p.y - 58 * k <= view.height
      )
    })
    .sort((a, b) => points[a.index].y - points[b.index].y)
  const streams = new Path2D()
  const seasonal = island.index % 4
  const links = points.map((_, i) =>
    neighbors(island, i).filter((n) => island.tiles[n].status === 'thriving'),
  )
  c.save()
  c.translate(origin.x, origin.y)
  c.scale(k, k)
  c.lineCap = c.lineJoin = 'round'
  if (island.index) bridge(c, points[island.cols * Math.floor(island.rows / 2)], -1)
  shore(c, island, seededRandom(world.id, island.index, -1))
  // Paint one meadow, then feather the edges of different biomes over it.
  for (const tile of tiles) {
    const { x, y } = points[tile.index]
    c.save()
    c.translate(x, y)
    if (tile.status === 'unlogged') {
      c.scale(0.93, 0.92)
      c.setLineDash([2, 2.4])
      path(c, '#b6cce93d', diamond, 0.7)
      if (interactive && next === tile.index) {
        c.setLineDash([])
        path(c, '#86ffcc', diamond, 1)
        glow(c, 0, 0, 13, '#58d1ab55')
        path(c, '#beffe2', 'M-3 0H3M0-3V3', 1.4)
      }
    } else {
      path(c, grassColors.thriving, diamond, 2)
      path(c, grassColors.thriving, diamond)
    }
    c.restore()
  }
  for (const { status, index } of tiles) {
    if (status === 'unlogged') continue
    const { x, y } = points[index],
      rng = seededRandom(world.id, island.index, index)
    c.save()
    c.translate(x, y)
    const palette = grassColors[status]
    if (status !== 'thriving') {
      const d = 'M-23 0C-20-6-12-4-8-9S3-14 9-9C14-5 23-6 23 0S15 5 10 9Q3 15-6 11C-11 6-19 9-23 0'
      for (let w = 6; w > 0; w -= 2) path(c, palette + '35', d, w)
      path(c, palette, d)
    }
    for (let i = 0; i < 32; i++) {
      const a = rng() * 2 * Math.PI
      const r = rng() ** 0.45
      const dx = 20 * Math.cos(a) * r,
        dy = 10 * Math.sin(a) * r
      oval(c, palette + '8e', dx, dy, 4 + rng() * 3, 2 + rng() * 2)
      oval(c, i % 3 ? '#f9e38235' : '#12353037', dx, dy, 0.25 + rng() * 2.4, 0.22 + rng() * 0.8)
    }
    glow(c, -7, -4, 17, status === 'missed' ? '#cc774d99' : '#e3ff8649')
    if (status === 'missed') dryGround(c, rng)
    if (status === 'partial') {
      rock(c, -4, 2, 7)
      oval(c, '#6c944b', -5, -2, 4, 1.8)
      for (let i = 0; i < 6; i++) oval(c, '#efdc875f', rng() * 11 - 10, rng() * 3 - 4, rng() + 0.5, 0.45)
    }
    if (status === 'rest') for (let i = 0; i < 4; i++) rock(c, -10 + i * 5, 5 - i * 2, 2.55)
    if (status === 'thriving') {
      for (const n of links[index]) {
        if (links[index].length < 2 && links[n].length < 2) continue
        const q = points[n]
        const mx = (q.x + x) / 2,
          my = (q.y + y) / 2
        streams.moveTo(x, y)
        streams.quadraticCurveTo(
          x + (mx - x) * 0.55 + (rng() - 0.5) * 6,
          y + (my - y) * 0.55 + (rng() - 0.5) * 7,
          mx,
          my,
        )
      }
      if (world.category === 'mindfulness') {
        oval(c, '#a0dd9a', 0, 1, 12, 5)
        oval(c, gradient(c, 0, -3, 0, 6, '#147889', '#4ed4c2', '#b1f4d0'), 0, 1, 11, 4.3)
      }
    }
    c.restore()
  }
  stream(c, streams)
  for (const { index, status } of tiles) {
    if (status === 'unlogged' || status === 'missed') continue
    const { x, y } = points[index],
      rng = seededRandom(world.id, island.index, index)
    const side = rng() > 0.5 ? 1 : -1,
      dense = links[index].length >= 2
    c.save()
    c.translate(x, y)
    if (status === 'thriving') {
      const category = world.category
      const kind =
        category === 'mindfulness' ? 'blossom' : category === 'fitness' || rng() > 0.42 ? 'pine' : 'oak'
      const height = (dense ? 35 : 25) + rng() * 12
      if (category === 'focus' && rng() < 0.55) {
        c.save()
        c.translate(side * 7, -1)
        c.scale(dense ? 1 : 0.82, dense ? 1 : 0.82)
        observatory(c)
        c.restore()
      } else {
        if (category === 'fitness' && dense) tree(c, -side * 12, -3, 15 + rng() * 12, rng, 'pine', seasonal)
        tree(c, side * 8, 0, height, rng, kind, seasonal)
      }
      leaves(c, -side * 14, 2, 4 + rng() * 3, rng, 'cool')
      leaves(c, side * 10, 4, 3 + rng() * 3, rng)
      if (category === 'focus' || rng() < 0.26) lamp(c, -side * 7, 4, 0.9)
    } else if (status === 'partial') {
      leaves(c, 8, 0, 5, rng, 'olive')
      leaves(c, 3, 3, 3, rng, 'olive')
    } else {
      for (let j = 0; j < 8; j++) {
        const xx = rng() * 8 - 14,
          yy = rng() * 5 - 4
        for (let i = 0; i < 3; i++)
          oval(c, '#458845', xx + Math.cos(i * 2), yy + Math.sin(i * 2) * 0.68, 1, 0.75)
      }
      lamp(c, 7, 1, 1.12)
    }
    if (status !== 'partial')
      for (let i = 0; i < 9; i++) {
        flower(c, rng() * 18 - 9, 4 + rng() * 4, 0.45 + rng() * 0.63, blooms[Math.floor(rng() * 4)])
      }
    c.restore()
  }
  if (next < 0 && world.islands[island.index + 1])
    bridge(c, points[island.cols * (Math.floor(island.rows / 2) + 1) - 1], 1)
  c.restore()
}

export function detailSeeds(world: GoalWorld, island: Island) {
  return island.tiles.flatMap(({ index, status }) => {
    if (status === 'unlogged') return []
    const p = project(island, index),
      rng = seededRandom(world.id, island.index, index)
    return [
      {
        ...p,
        status,
        phase: rng() * 6,
        water:
          status === 'thriving' &&
          (world.category === 'mindfulness' ||
            neighbors(island, index).some((n) => island.tiles[n].status === 'thriving')),
        seeds: Array.from({ length: 8 }, () => ({ x: rng() * 22 - 11, y: 3 + rng() * 5, s: rng() })),
      },
    ]
  })
}

type Accents = ReturnType<typeof detailSeeds>

export function microTerrain(c: Brush, seeds: Accents, lod: number) {
  if (!lod) return
  c.globalAlpha = lod
  for (const p of seeds) {
    for (let i = 0; i < 5; i++) {
      const s = p.seeds[i],
        x = p.x + s.x,
        y = p.y + s.y
      if (i < 2 || p.status === 'missed') {
        oval(c, '#443e368c', x, y, 0.85, 0.44)
        oval(c, '#c5baa9', x - 0.18, y - 0.21, 0.62, 0.34)
      } else flower(c, x, y, 0.79, blooms[i % 4], true)
    }
  }
  c.globalAlpha = 1
}

// Animate only visible blades, glints and motes, batching the grass in two strokes.
export function details(c: Brush, seeds: Accents, time: number, lod: number) {
  c.lineCap = 'round'
  const tufts = new Path2D(),
    blades = new Path2D(),
    ripples = new Path2D()
  for (const p of seeds) {
    if (p.status === 'missed') continue
    const wave = Math.sin(time * 1.6 + p.phase)
    for (let i = 0; i < 2; i++) {
      const s = p.seeds[i],
        x = p.x + s.x,
        y = p.y + s.y
      tufts.moveTo(x, y)
      tufts.quadraticCurveTo(x, y - 1, x + wave * 0.65 + s.s - 0.5, y - 2.3)
    }
    if (lod <= 0) continue
    c.globalAlpha = lod
    if (p.water)
      for (let i = 0; i < 2; i++) {
        const x = p.x + wave * 1.5 + i - 1,
          y = p.y + i * 0.8 - 0.5,
          r = 1 + Math.cos(time + i + p.phase) * 0.7
        ripples.moveTo(x - r, y)
        ripples.lineTo(x + r, y)
      }
    for (let i = 5; i < (p.phase < 3 ? 6 : 7); i++) {
      const s = p.seeds[i],
        x = p.x + s.x,
        y = p.y + s.y
      for (let j = -1; j <= 1; j++) {
        blades.moveTo(x, y)
        blades.quadraticCurveTo(
          x + j * 0.29,
          y - 2,
          x + wave + j * 0.85,
          y - 2.4 - s.s * 1.5 + Math.abs(j) * 0.45,
        )
      }
    }
    if (p.status === 'thriving' && p.phase < 2.7) {
      const x = p.x + Math.cos(p.phase + time * 0.7) * 12,
        y = p.y - 14 + wave * 5
      glow(c, x, y, 3, '#ffdf7177')
      oval(c, '#fffcab', x, y, 0.46)
    }
  }
  if (lod) {
    path(c, '#dbf37d', blades, 0.28)
    path(c, '#e0fff6bb', ripples, 0.3)
  }
  c.globalAlpha = 1
  path(c, '#cce974b0', tufts, 0.55)
}
