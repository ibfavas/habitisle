export type Brush = CanvasRenderingContext2D
export type Random = () => number
type Ink = string | CanvasGradient

export function layer(width: number, height: number) {
  const canvas = document.createElement('canvas')
  canvas.width = Math.ceil(width)
  canvas.height = Math.ceil(height)
  return canvas.getContext('2d')!
}
export function gradient(c: Brush, x: number, y: number, u: number, v: number, ...colors: string[]) {
  const g = c.createLinearGradient(x, y, u, v)
  colors.forEach((color, i) => g.addColorStop(i / (colors.length - 1), color))
  return g
}
export function oval(c: Brush, color: Ink, x: number, y: number, rx: number, ry = rx, rotation = 0) {
  c.beginPath()
  c.ellipse(x, y, rx, ry, rotation, 0, Math.PI * 2)
  c.fillStyle = color
  c.fill()
}
export function glow(c: Brush, x: number, y: number, r: number, color: string) {
  const g = c.createRadialGradient(x, y, 0, x, y, r)
  g.addColorStop(0, color)
  g.addColorStop(1, color.slice(0, 7) + '00')
  c.fillStyle = g
  c.fillRect(x - r, y - r, 2 * r, 2 * r)
}
export function path(c: Brush, ink: Ink, d: string | Path2D, width = 0) {
  const p = typeof d === 'string' ? new Path2D(d) : d
  if (width) {
    c.strokeStyle = ink
    c.lineWidth = width
    c.stroke(p)
  } else {
    c.fillStyle = ink
    c.fill(p)
  }
}

export function rock(c: Brush, x: number, y: number, r: number, dry = false) {
  c.save()
  c.translate(x, y)
  c.scale(r, r)
  oval(c, '#0919285e', 0.22, 0.13, 1.18, 0.45)
  path(
    c,
    gradient(
      c,
      -0.4,
      -1,
      0.2,
      0.25,
      ...(dry ? ['#c3a48d', '#846a63', '#4a4148'] : ['#c6cead', '#718478', '#334950']),
    ),
    'M-1 0Q-1.1-.36-.61-.75Q-.31-1.05.39-.85L.84-.52Q1.3.11.71.24Q-.22.58-1 0',
  )
  path(c, '#ffedc054', 'M-.97-.22Q-.69-.99.23-.85Q.67-.77.67-.55Q.27-.27-.97-.22')
  c.restore()
}

export function lamp(c: Brush, x: number, y: number, size = 1) {
  c.save()
  c.translate(x, y)
  c.scale(size, size)
  oval(c, '#2b37275c', 0, 0, 4, 1.35)
  path(c, '#493634', 'M0 0V-8', 1.5)
  path(c, '#ffbd5a', 'M-.54-.8V-7', 0.35)
  path(c, '#543630', 'M-2.7-12L-2-6H2L2.7-12Z')
  path(c, '#ffb435', 'M-2-11L-1.45-7H1.45L2-11Z')
  path(c, '#392f34', 'M-3.3-11Q-.8-12 0-14.5Q.7-12 3.3-11Z')
  path(c, '#ffda80', 'M-3-11L0-13.7', 0.48)
  glow(c, 0, -9, 15, '#ff902593')
  glow(c, 0, -9, 6, '#ffce52ea')
  oval(c, '#fffddc', 0, -9, 1.18, 2.05)
  c.restore()
}

const leafColors = {
  green: ['#103f35', '#1d7449', '#5fab4d', '#c2dd61'],
  olive: ['#53482d', '#8a7533', '#cf9138', '#ffce6c'],
  pink: ['#863953', '#c75378', '#f392a5', '#ffdad0'],
  cool: ['#103834', '#16614d', '#279464', '#99da76'],
}
export function leaves(
  c: Brush,
  x: number,
  y: number,
  r: number,
  rng: Random,
  kind: keyof typeof leafColors = 'green',
) {
  const [low, mid, light, high] = leafColors[kind]
  const paint = gradient(c, x - r * 0.4, y - r, x + r * 0.25, y + r, high, light, mid, low)
  oval(c, low, x, y + r * 0.15, r, r * 0.76)
  for (let i = 0; i < 12; i++) {
    const a = (i * Math.PI) / 6,
      b = r * (0.29 + rng() * 0.2)
    oval(c, paint, x + Math.cos(a) * r * 0.65, y + Math.sin(a) * r * 0.55, b, b * 0.95)
  }
  oval(c, paint, x, y, r * 0.8, r * 0.65)
  for (let i = 0; i < 18; i++) {
    const dx = (rng() - 0.5) * 1.6,
      dy = (rng() - 0.6) * 1.1
    oval(
      c,
      dx * 0.45 + dy < -0.42 ? high : dy < -0.1 ? light : mid,
      x + r * dx,
      y + r * dy,
      r * (0.04 + rng() * 0.09),
      r * 0.052,
      rng() * 2 - 1,
    )
  }
}
export function tree(
  c: Brush,
  x: number,
  y: number,
  h: number,
  rng: Random,
  kind: 'pine' | 'oak' | 'blossom',
  season = 0,
) {
  c.save()
  c.translate(x, y)
  c.scale(h / 40, h / 40)
  oval(c, '#092e3363', 5, -0.4, 16, 4, 0.12)
  path(c, gradient(c, -2, 0, 2, 0, '#c39351', '#623f2d', '#3a3031'), 'M-3 0Q-1-4-1-28L1-28Q.8-5 3 0Q0 1-3 0')
  if (kind === 'pine') {
    for (let j = 0; j < 6; j++) {
      const y = -5 - j * 5,
        w = 11 - j * 1.42,
        t = -22 - j * 3.65
      const branch = new Path2D()
      branch.moveTo(0, t)
      for (const side of [-1, 1]) {
        branch.quadraticCurveTo(side * w * 0.24, y - 5, side * w, y - 1)
        for (let i = 0; i < 4; i++) {
          const a = side * w * (1 - i / 4),
            b = a - side * w * 0.25
          branch.quadraticCurveTo(a, y + rng() * 1.9, b, y - 1 + rng() * 2)
        }
        branch.lineTo(0, t)
      }
      path(
        c,
        gradient(c, -w * 0.65, y - 9, w * 0.4, y + 1, '#98d269', '#2c9458', '#10644c', '#0b413e'),
        branch,
      )
      for (let i = 0; i < 8; i++) {
        const dx = (rng() - 0.6) * w,
          yy = y - 1 - rng() * (1 - Math.abs(dx / w)) * 6
        path(
          c,
          season === 3 ? '#d7f7eaac' : dx < 0 ? '#d0e66b80' : '#73bb6575',
          `M${dx} ${yy}q-1.2 1.6 -3 2q1 .8 3 -2`,
        )
      }
    }
  } else {
    path(c, '#563b2c', 'M0-6Q0-15-11-21M0-10Q4-19 9-20', 1.5)
    for (const [a, b, r] of [
      [0, -23, 12],
      [9, -21, 7],
      [-9, -22, 8],
      [5, -28, 8],
      [-4, -31, 9],
      [-2, -22, 7],
    ]) {
      leaves(
        c,
        a,
        b,
        r,
        rng,
        kind === 'blossom' ? 'pink' : season === 2 ? 'olive' : season === 3 ? 'cool' : 'green',
      )
    }
  }
  c.restore()
}
export function flower(c: Brush, x: number, y: number, r: number, color: string, petals = false) {
  if (petals)
    for (let j = 0; j < 5; j++) {
      const a = j * 1.257
      oval(c, color, x + Math.cos(a) * r * 0.72, y + Math.sin(a) * r * 0.6, r * 0.55, r * 0.37, a)
    }
  else oval(c, color, x, y, r, r * 0.84)
  oval(c, '#ffca42', x, y, r * 0.38)
}

export function mark(c: Brush, x: number, y: number, size: number) {
  c.save()
  c.translate(x, y)
  c.scale(size / 40, size / 40)
  path(c, gradient(c, 0, 21, 0, 39, '#a17854', '#45405a'), 'M2 22L38 22Q34 38 20 39Q5 36 2 22')
  oval(c, gradient(c, 0, 14, 0, 30, '#baf67c', '#40c68c', '#13917b'), 20, 22, 19, 7)
  path(c, '#88f5fa', 'M23 24Q26 32 23 39L29 37L29 24')
  path(
    c,
    gradient(c, 7, 1, 27, 24, '#eaff87', '#80f6a4', '#19b080'),
    'M20 24C21 11 21 2 37 2Q37 16 22 16L21 24ZM20 21Q19 6 4 7Q4 19 20 21',
  )
  c.restore()
}
export function logo(canvas: HTMLCanvasElement) {
  mark(canvas.getContext('2d')!, 0, 0, canvas.width)
}
