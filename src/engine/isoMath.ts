import type { Camera, Island, Point, View } from '../types/habit.ts'

export const halfWidth = 24
export const halfHeight = 13
export const home = (): Camera => ({ x: 0, y: 0, zoom: 1 })

export function project(island: Island, index: number): Point {
  const col = (index % island.cols) - (island.cols - 1) / 2
  const row = Math.floor(index / island.cols) - (island.rows - 1) / 2
  return { x: (col - row) * halfWidth, y: (col + row) * halfHeight }
}

export function toScreen(point: Point, view: View, camera: Camera): Point {
  const k = view.scale * camera.zoom
  return { x: view.center.x + camera.x + point.x * k, y: view.center.y + camera.y + point.y * k }
}

export function fromScreen(point: Point, view: View, camera: Camera): Point {
  const k = view.scale * camera.zoom
  return { x: (point.x - view.center.x - camera.x) / k, y: (point.y - view.center.y - camera.y) / k }
}

export function tileAt(island: Island, point: Point, view: View, camera: Camera) {
  const { x, y } = fromScreen(point, view, camera)
  const col = Math.floor((y / halfHeight + x / halfWidth + island.cols) / 2)
  const row = Math.floor((y / halfHeight - x / halfWidth + island.rows) / 2)
  if (col < 0 || row < 0 || col >= island.cols || row >= island.rows) return -1
  return row * island.cols + col
}

export function zoomAt(camera: Camera, view: View, anchor: Point, zoom: number) {
  const world = fromScreen(anchor, view, camera)
  camera.zoom = Math.min(4, Math.max(0.7, zoom))
  const after = toScreen(world, view, camera)
  camera.x += anchor.x - after.x
  camera.y += anchor.y - after.y
}

export function neighbors(island: Island, index: number) {
  const { cols, tiles } = island
  const result: number[] = []
  if (index >= cols) result.push(index - cols)
  if (index < tiles.length - cols) result.push(index + cols)
  if (index % cols) result.push(index - 1)
  if (index % cols !== cols - 1) result.push(index + 1)
  return result
}
