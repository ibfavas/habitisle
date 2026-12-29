import type { GoalWorld, Island } from '../types/habit.ts'
import { insights } from '../store/insights.ts'
import { health } from '../store/worlds.ts'
import { home } from './isoMath.ts'
import { glow, gradient, layer, mark, oval } from './paint.ts'
import { details, detailSeeds, drawTerrain, microTerrain } from './terrain.ts'
import { seededRandom } from './seededRandom.ts'

export async function shareCardGenerator(world: GoalWorld, island: Island) {
  await document.fonts.load('900 80px Nunito')
  const c = layer(1080, 1920)
  const stats = insights([island]),
    mood = health(island)
  const accent = mood > 0.66 ? '#98ffd2' : mood > 0.35 ? '#ffdf9a' : '#ffc0a0'
  const ecosystem = !stats.logged
    ? 'Untouched Island'
    : mood > 0.84
      ? 'Lush Sanctuary'
      : mood > 0.66
        ? 'Blooming Grove'
        : mood > 0.35
          ? 'Quiet Meadow'
          : 'Misty Highlands'
  const random = seededRandom(world.id, island.index, -2)
  c.fillStyle = gradient(c, 0, 0, 0, 1920, '#080f24', '#162d48', '#101f34', '#090e1d', '#080c17')
  c.fillRect(0, 0, 1080, 1920)
  glow(c, 540, 687, 775, `#19cba2${Math.round(60 + 120 * mood).toString(16)}`)
  glow(c, 185, 770, 640, '#c9a55b4d')
  glow(c, 1060, 440, 680, '#aa8bff47')
  for (let i = 0; i < 190; i++) {
    const x = random() * 1080,
      y = random() * 1150
    const r = 0.35 + random() ** 3 * 2.5
    oval(c, '#ffffddb3', x, y, r)
    if (r > 2.1) glow(c, x, y, 16, '#fffabb75')
  }
  for (let i = 0; i < 4; i++) {
    c.beginPath()
    c.ellipse(540, 772, 460 + i * 70, 237 + i * 31, 0, 0, Math.PI * 2)
    c.strokeStyle = '#b4ffe128'
    c.lineWidth = 1.8
    c.stroke()
  }
  const text = (label: string, x: number, y: number, size: number, color = '#f9fcff', weight = 850) => {
    c.fillStyle = color
    c.font = `${weight} ${size}px Nunito, sans-serif`
    c.textAlign = 'center'
    c.fillText(label, x, y)
  }
  const pill = (x: number, y: number, w: number, h: number) => {
    c.beginPath()
    c.roundRect(x, y, w, h, h / 2)
    c.fillStyle = '#ffffff0d'
    c.fill()
    c.strokeStyle = '#d8e9ff39'
    c.lineWidth = 2
    c.stroke()
  }
  const duration =
    world.durationType === '1y' ? '1 Year' : world.durationType === 'endless' ? 'Endless' : null
  const badge = duration ? `${duration} · ${island.seasonLabel}` : `${stats.total}-Day Island`
  pill(320, 97, 440, 77)
  text(badge, 540, 148, 36, accent)
  let size = 92
  const title = Array.from(world.title)
  function lines() {
    c.font = `950 ${size}px Nunito, sans-serif`
    const rows: string[] = []
    let row = ''
    for (const char of title) {
      if (c.measureText(row + char).width > 945) {
        const cut = row.lastIndexOf(' ')
        const end = cut > row.length * 0.5 ? cut : row.length
        rows.push(row.slice(0, end))
        row = row.slice(end).trimStart()
      }
      row += char
    }
    return [...rows, row]
  }
  while (size > 30 && lines().length * size > 168) size -= 2
  const rows = lines()
  rows.forEach((row, i) =>
    text(row, 540, 300 + size * (i - (rows.length - 1) / 2 + 0.25), size, '#ffffff', 950),
  )
  const scale = 942 / ((island.cols + island.rows) * 24 + 16)
  drawTerrain(c, world, island, { width: 1080, height: 1920, scale, center: { x: 540, y: 755 } }, home())
  c.save()
  c.translate(540, 755)
  c.scale(scale, scale)
  const accents = detailSeeds(world, island)
  microTerrain(c, accents, 1)
  details(c, accents, 0, 1)
  c.restore()
  const count = String(stats.logged)
  c.font = '1000 174px Nunito'
  const a = c.measureText(count).width
  const remaining = ` / ${stats.total} Days`
  c.font = '850 76px Nunito'
  const b = c.measureText(remaining).width
  text(count, 540 - b / 2, 1260, 174, accent, 1000)
  text(remaining, 540 + a / 2, 1254, 76)
  text(`${ecosystem} · ${Math.round(mood * 100)}% health`, 540, 1352, 46, '#ddedf6', 750)
  const labels = ['Best Streak', 'Thriving Days', 'Comebacks']
  ;[stats.best, stats.counts.thriving, stats.comebacks].forEach((value, i) => {
    const x = 220 + 320 * i
    pill(x - 151, 1442, 302, 164)
    text(String(value), x, 1523, 63)
    text(labels[i], x, 1571, 30, '#c3d2e9', 700)
  })
  mark(c, 394, 1742, 58)
  text('HabitIsle', 574, 1788, 53, '#eefaff', 950)
  text('Built one day at a time', 540, 1849, 32, '#a6b9d0', 650)
  return new Promise<File>((resolve, reject) =>
    c.canvas.toBlob((blob) => {
      if (!blob) reject(new Error('Could not create the PNG.'))
      else resolve(new File([blob], 'HabitIsle.png', { type: 'image/png' }))
    }, 'image/png'),
  )
}
