export function seededRandom(worldId: string, islandIndex: number, tileIndex: number) {
  let state = 2166136261
  for (const char of JSON.stringify([worldId, islandIndex, tileIndex])) {
    state = Math.imul(state ^ char.charCodeAt(0), 16777619)
  }
  return () => {
    state = (state + 0x6d2b79f5) | 0
    let n = Math.imul(state ^ (state >>> 15), 1 | state)
    n ^= n + Math.imul(n ^ (n >>> 7), 61 | n)
    return ((n ^ (n >>> 14)) >>> 0) / 4294967296
  }
}
