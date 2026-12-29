// Generate a single atomic offline cache for this build, including hashed Vite assets.
import { readdirSync, readFileSync, writeFileSync } from 'node:fs'
import { createHash } from 'node:crypto'

const files = readdirSync('dist', { recursive: true, withFileTypes: true })
  .filter((file) => file.isFile() && file.name !== 'sw.js')
  .map((file) => (file.parentPath + '/' + file.name).slice(5).replaceAll('\\', '/'))
const hash = createHash('sha256')
for (const file of files) hash.update(file).update(readFileSync('dist/' + file))

writeFileSync(
  'dist/sw.js',
  `
const prefix = 'habitisle-' + self.registration.scope
const name = prefix + '-${hash.digest('hex').slice(0, 16)}'
self.addEventListener('install', event => event.waitUntil(
  caches.open(name).then(cache => cache.addAll(${JSON.stringify(files)}))
))
self.addEventListener('activate', event => event.waitUntil(
  caches.keys().then(keys => Promise.all(keys.filter(key => key.startsWith(prefix + '-') && key !== name)
    .map(key => caches.delete(key)))).then(() => self.clients.claim())
))
self.addEventListener('fetch', event => {
  if (event.request.method !== 'GET') return
  event.respondWith(caches.open(name).then(async cache =>
    await cache.match(event.request.mode === 'navigate' ? 'index.html' : event.request, { ignoreVary: true }) || fetch(event.request)
  ))
})
`,
)
