import { flower, glow, gradient, lamp, layer, leaves, oval, path, rock, tree } from './paint.ts'
import { seededRandom } from './seededRandom.ts'

export function coverArt() {
  const c = layer(1344, 1068)
  c.scale(6, 6)
  c.translate(112, 101)
  c.lineJoin = c.lineCap = 'round'
  const rng = seededRandom('cove', 0, 1)
  for (let i = 0; i < 5; i++) oval(c, '#40daca19', 0, 28, 103 - i * 3, 42 - i * 2)
  for (let i = 0; i < 130; i++) {
    const a = rng() * Math.PI * 2,
      d = 0.88 + rng() * 0.24
    oval(
      c,
      i % 3 ? '#8cf7dc72' : '#135571',
      93 * d * Math.cos(a),
      26 + 39 * d * Math.sin(a),
      1 + rng() * 5,
      0.34,
    )
  }
  oval(c, '#123142', 0, 25, 86, 37)
  for (let i = 0; i <= 42; i++) {
    const a = (i / 42) * Math.PI,
      x = 84 * Math.cos(a),
      y = 11 + 45 * Math.sin(a)
    rock(c, x, y + 3, 6 + rng() * 6)
    oval(
      c,
      gradient(c, x - 5, y - 20, x + 6, y, '#817465', '#504950', '#263441'),
      x,
      y - 10,
      6 + rng() * 4,
      9 + rng() * 5,
    )
    if (i % 3 === 0) rock(c, x + 4, y + 5, 3 + rng() * 4)
  }
  path(
    c,
    gradient(c, 0, -16, 0, 48, '#2a8058', '#9aba45', '#69ae39', '#23684b'),
    'M-89 0C-84-43 70-55 88-4C99 18 38 37 10 43C-34 46-93 19-89 0',
  )
  for (let i = 0; i < 180; i++) {
    const x = rng() * 166 - 83,
      y = rng() * 36
    if ((x * x) / 7500 + (y * y) / 1550 < 1)
      oval(c, i % 2 ? '#e7ed665c' : '#0d825043', x, y, rng() * 3 + 0.2, rng() * 0.78 + 0.15)
  }
  for (const [x, y, h] of [
    [-49, -8, 67],
    [-32, -15, 69],
    [-66, -6, 48],
    [27, -9, 54],
    [45, -12, 63],
    [61, -7, 49],
    [72, -3, 34],
  ])
    tree(c, x, y, h, rng, 'pine')
  for (let i = -4; i <= 4; i++) leaves(c, i * 18, -2, 11, rng, 'cool')
  const river = 'M46-5C47 7 16 6 31 19Q41 26 17 42'
  path(c, '#258061', river, 18)
  path(c, '#9feaca', river, 14)
  path(c, '#179ba7', river, 12)
  path(c, '#55dad5', river, 8)
  path(
    c,
    gradient(c, 7, 0, 25, 0, '#b4fdf2', '#56d9ed', '#2eb4d6', '#c4ffeb'),
    'M10 40Q12 51 5 64L27 64Q21 55 25 36Z',
  )
  oval(c, '#76e9e8', 16, 64, 19, 3.4)
  for (let i = 0; i < 24; i++)
    oval(c, '#defff2d6', 5 + rng() * 21, 62 + rng() * 4, 1 + rng() * 3, 1 + rng() * 1.5)
  path(c, '#e0b76a', 'M-8 0C-23 15 7 25-12 40', 10)
  for (let i = 0; i < 18; i++) oval(c, '#f8d992', -11 + Math.sin(i * 0.45) * 4, i * 2, 2 + rng() * 2, 0.8)
  // Sunlit timber cottage and a curved, tiled roof.
  path(c, gradient(c, -25, -29, 0, 5, '#ffbe79', '#dd8045', '#91432e'), 'M-33-21L-13-51L7-20V7L-33 1Z')
  path(c, gradient(c, 7, -15, 31, 0, '#8a3827', '#522e34'), 'M7-20L31-34V-3L7 7Z')
  for (let i = 0; i < 6; i++) path(c, '#622e2877', `M-33 ${-21 + i * 4}l40 6l24-10`, 0.8)
  path(c, '#572c2b', 'M-32-23V0L6 6V-21M30-32V-4L6 6M-32-21L4-16', 2.1)
  path(c, '#642d26', 'M-15 3V-10Q-10-18-3-10V5Z')
  path(c, '#be6730', 'M-13 3V-9Q-9-15-5-9V4Z')
  oval(c, '#ffec81', -7, 0, 0.9)
  for (const [x, y] of [
    [-24, -10],
    [-13, -29],
    [15, -7],
    [25, -11],
  ]) {
    c.save()
    c.translate(x, y)
    const d = 'M-4 5V-4Q0-8 4-4V5Z'
    path(c, '#522835', d, 3)
    path(c, gradient(c, 0, -5, 0, 5, '#ff8924', '#fff397'), d)
    path(c, '#7d3828', 'M0-5V5M-4 0H4', 0.9)
    glow(c, 0, 0, 15, '#ff9c3c92')
    c.restore()
  }
  path(c, '#522936', 'M-41-18Q-25-29-14-56L14-62Q24-43 39-29L7-16Q-6-27-14-48Q-27-23-41-18')
  path(
    c,
    gradient(c, -6, -51, 20, -18, '#ffb348', '#eb5a2d', '#973138'),
    'M-14-55L14-62Q24-44 39-31L7-20Q-5-33-14-55',
  )
  for (let i = 0; i < 7; i++) {
    const a = i / 7,
      x = -14 + 15 * a + 6 * a * a,
      y = -55 + 35 * a
    path(c, '#9f342779', `M${x} ${y}l${28 + 4 * a} ${-7 - 4 * a}`, 1.25)
    for (let j = 0; j < 7; j++) oval(c, '#ffb04778', x + 3 + j * 4, y + 2 - j * 1.3, 1.7, 0.68, -0.3)
  }
  path(c, '#ffba5b', 'M-41-21Q-26-32-14-56L14-63M-14-56Q-4-32 8-20L38-31', 1.9)
  path(c, '#963f36', 'M6-53V-69H14V-55Z')
  path(c, '#efa262', 'M6-55V-68H14', 1.45)
  path(c, '#5c3541', 'M5-70H15', 3.6)
  for (let j = 0; j < 3; j++) path(c, '#995131', `M-17 ${4 + j * 2}l16 2`, 1.8)
  for (const [x, y, h] of [
    [-70, 6, 41],
    [-49, 10, 47],
    [67, 6, 38],
    [55, 13, 45],
    [-36, 14, 26],
  ])
    tree(c, x, y, h, rng, 'pine')
  for (let i = 0; i < 40; i++) {
    const a = rng() * Math.PI,
      x = 78 * Math.cos(a)
    if (x < -19 || x > 31) leaves(c, x, 32 * Math.sin(a) - 2, rng() * 5 + 3, rng, i % 2 ? 'green' : 'cool')
  }
  for (let i = 0; i < 8; i++) {
    const x = 13 + 3.2 * i
    path(c, '#673728', `M${x} 11l1 10`, 3.5)
    path(c, '#e2a454', `M${x} 10l1 9`, 2.8)
  }
  for (const [x, y] of [
    [-19, 10],
    [3, 12],
    [13, 18],
    [37, 18],
    [-28, 30],
  ])
    lamp(c, x, y)
  for (let i = 0; i < 98; i++) {
    const x = rng() * 147 - 75,
      y = rng() * 34 + 4
    if ((x < -19 || x > 41 || (x > 0 && x < 10)) && (x * x) / 6200 + (y * y) / 1580 < 1)
      flower(c, x, y, 0.6 + rng() * 0.68, i % 3 ? '#fff1b2' : '#ff7772', true)
  }
  return c.canvas
}
