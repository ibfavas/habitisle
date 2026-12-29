const key = 'habitisle.v1'

export const storageAdapter = {
  async read(): Promise<string | null> {
    return localStorage.getItem(key)
  },
  async write(json: string): Promise<void> {
    localStorage.setItem(key, json)
  },
}
