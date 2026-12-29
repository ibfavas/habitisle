import { glow, gradient, layer, oval, path } from './paint.ts'
import { seededRandom } from './seededRandom.ts'

export function landscape(width: number, height: number, horizon: number, dpr: number, gloomy: boolean) {
  const c = layer(width * dpr, height * dpr)
  c.scale(dpr, dpr)
  const rng = seededRandom('night', 0, 0)
  const w = width,
    h = horizon
  c.fillStyle = gradient(
    c,
    0,
    0,
    0,
    h,
    ...(gloomy ? ['#0a1020', '#28344d', '#635c74', '#967675'] : ['#080f21', '#142450', '#316594', '#e7b698']),
  )
  c.fillRect(0, 0, w, h + 1)
  const mx = w * 0.5 + Math.min(w * 0.31, 195),
    my = h * 0.38,
    r = Math.min(w * 0.047, h * 0.08, 25)
  for (let i = 0; i < (w * h) / 820; i++) {
    const x = rng() * w,
      y = rng() * h * 0.8
    if (y < 70 && Math.abs(x - w / 2) < 240) continue
    const size = 0.28 + rng() ** 5 * 1.2
    oval(c, '#fffbdfbc', x, y, size)
    if (size > 1) {
      glow(c, x, y, 8, '#a4dcff8a')
      oval(c, '#f0faffaa', x, y, 0.45, 3.8)
      oval(c, '#ecfbffbc', x, y, 3.2, 0.4)
    }
  }
  glow(c, mx, my, r * 5, '#78e6ff44')
  glow(c, mx, my, r * 2, '#fff6ba54')
  c.save()
  c.translate(mx, my)
  c.scale(r, r)
  path(c, gradient(c, 0, -1, 0, 1, '#fffee6', '#ffde97'), 'M.06-1A1 1 0 1 0 1 .22A.85 .85 0 0 1 .06-1')
  c.restore()
  for (let i = 0; i < w / 55; i++) {
    const x = rng() * w,
      y = h * (0.48 + rng() * 0.33)
    const color = gradient(c, 0, y - 19, 0, y + 12, '#e4ddff06', '#ffdded33', '#eec1de00')
    c.save()
    c.translate(x, 0)
    c.scale(0.4 + rng(), 1)
    path(c, color, `M-100 ${y}q40-3 54-11t30-3q22-23 49 0q20-2 36 9l43 5q-98 13-212 0`)
    c.restore()
  }
  c.fillStyle = gradient(
    c,
    0,
    h,
    0,
    height,
    ...(gloomy
      ? ['#4a445a', '#25283d', '#111828', '#090b10', '#090b10']
      : ['#207594', '#103858', '#091c32', '#090e19', '#090b10']),
  )
  c.fillRect(0, h, w, height - h)
  for (let j = 0; j < 4; j++) {
    const baseline = h - 20 + j * 9
    const terrain = new Path2D()
    terrain.moveTo(0, baseline)
    for (let x = 0; x <= w + 5; x += 4) {
      const dist = Math.min(1, Math.max(0, (Math.abs(w / 2 - x) - j * 44) / 95))
      const height =
        (38 + Math.sin(x * 0.034 + j * 2) * 13 + Math.sin(x * 0.056 + j) * 12 + Math.sin(x * 0.008) * 18) *
        (1 - j * 0.16) *
        dist
      const y = baseline - height - rng() * 3
      terrain.lineTo(x, y)
      if (j >= 2 && dist > 0.25) {
        const s = dist * (5 + rng() * 25)
        terrain.lineTo(x + 2, y - s)
        terrain.lineTo(x + 5, y + 2)
      }
    }
    terrain.lineTo(w + 5, baseline + 7)
    terrain.lineTo(0, baseline + 7)
    const shade = ['#586084', '#333f66', '#1c3152', '#0d233b'][j]
    path(
      c,
      gradient(
        c,
        0,
        baseline - 80,
        0,
        baseline + 7,
        shade,
        shade,
        gloomy ? '#323448' : ['#938298', '#616586', '#344564', '#112c42'][j],
      ),
      terrain,
    )
  }
  for (let i = 0; i < w * 1.5; i++) {
    const d = rng() ** 2,
      x = rng() * w,
      y = h + 16 + d * (height - h) * 0.53
    c.globalAlpha = 0.38 * (1 - d) ** 2
    oval(
      c,
      Math.abs(x - mx) < rng() * 55 ? '#fff0ba' : rng() > 0.48 ? '#71dee9' : '#071d33',
      x,
      y,
      1 + rng() * 10,
      0.24 + rng() * 0.62,
    )
  }
  return c.canvas
}
