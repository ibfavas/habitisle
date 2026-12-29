import { useEffect, useState } from 'react'
import { Download, Share2 } from 'lucide-react'
import type { Close, GoalWorld, Island } from '../types/habit.ts'
import { shareCardGenerator } from '../engine/shareCardGenerator.ts'
import { Modal } from './Modal.tsx'

export function ShareModal({ world, island, close }: { world: GoalWorld; island: Island; close: Close }) {
  const [image, setImage] = useState<{ file: File; url: string }>()
  const [message, setMessage] = useState('')
  useEffect(() => {
    let active = true,
      url = ''
    shareCardGenerator(world, island)
      .then((file) => {
        if (!active) return
        url = URL.createObjectURL(file)
        setImage({ file, url })
      })
      .catch(() => {
        if (active) setMessage('Unable to render this island. Close and try again.')
      })
    return () => {
      active = false
      if (url) URL.revokeObjectURL(url)
    }
  }, [world, island])
  function save(fallback = false) {
    if (!image) return
    const a = document.createElement('a')
    a.href = image.url
    a.download = image.file.name
    a.click()
    setMessage(
      fallback ? 'Image sharing is unavailable. Downloading the PNG instead.' : 'PNG download started.',
    )
  }
  async function share() {
    if (!image) return
    const data = { files: [image.file] }
    try {
      if (!navigator.share || !navigator.canShare?.(data)) return save(true)
      await navigator.share(data)
      setMessage('Image shared.')
    } catch (error) {
      if (error instanceof Error && error.name === 'AbortError') return
      save(true)
    }
  }
  return (
    <Modal title="Share island" close={close}>
      {image ? (
        <img
          className="story"
          src={image.url}
          alt={world.title + ' · ' + island.seasonLabel + ' progress card'}
        />
      ) : (
        !message && <p role="status">Painting your island…</p>
      )}
      <div className="share-actions">
        <button className="primary" disabled={!image} onClick={share}>
          <Share2 size={18} />
          Share Image
        </button>
        <button className="secondary" disabled={!image} onClick={() => save()}>
          <Download size={18} />
          Save PNG
        </button>
      </div>
      {message && (
        <small className="block mt-2" role="status">
          {message}
        </small>
      )}
    </Modal>
  )
}
