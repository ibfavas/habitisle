import { useRef, useState } from 'react'
import { Download, Gamepad2, Upload, Volume2 } from 'lucide-react'
import { useHabitStore } from '../store/useHabitStore.ts'
import { localDate } from '../store/worlds.ts'
import { readBackup } from '../store/validation.ts'
import { Reminder } from './Reminder.tsx'
import type { Close, GoalWorld } from '../types/habit.ts'
import { Modal } from './Modal.tsx'

export function SettingsModal({ close, world }: { close: Close; world?: GoalWorld }) {
  const store = useHabitStore()
  const picker = useRef<HTMLInputElement>(null)
  const [message, setMessage] = useState('')
  const [pending, setPending] = useState('')
  function download() {
    const url = URL.createObjectURL(new Blob([store.exportWorlds()], { type: 'application/json' }))
    const a = document.createElement('a')
    a.href = url
    a.download = `habitisle-${store.demo ? 'demo-' : ''}${localDate()}.json`
    a.click()
    window.setTimeout(() => URL.revokeObjectURL(url), 5000)
    setMessage('Backup download started.')
  }
  async function load(file: File) {
    setPending('')
    try {
      const json = await file.text()
      const { worlds } = readBackup(json)
      if (!worlds.length) throw new Error('This backup contains no worlds.')
      if (store.personal.worlds.length || store.error) {
        setPending(json)
        setMessage(
          `Replace your personal worlds with ${worlds.length} from this backup? This cannot be undone.`,
        )
      } else restore(json)
    } catch (e) {
      setMessage(e instanceof Error ? e.message : 'Could not open this file.')
    }
  }
  function restore(json: string) {
    store.importWorlds(json)
    setPending('')
    setMessage('Worlds restored successfully.')
  }
  return (
    <Modal title="Settings" close={close}>
      <div className="grid gap-3">
        {world && (
          <section>
            <strong className="block truncate mb-2">{world.title}</strong>
            <Reminder time={world.reminderTime} change={store.setReminder} />
          </section>
        )}
        <button className="list-button" role="switch" aria-checked={store.audio} onClick={store.toggleAudio}>
          <Volume2 size={20} />
          Ambient Audio
          <span className="toggle" />
        </button>
        <button
          className="list-button"
          role="switch"
          aria-checked={!!store.demo}
          onClick={() => {
            store.toggleDemo()
            close()
          }}
        >
          <Gamepad2 size={20} />
          Demo Mode
          <span className="toggle" />
        </button>
        <small>
          {store.demo
            ? 'Leave to return to your goals. Demo edits will be discarded.'
            : 'Explore two sample worlds. Your goals stay separate.'}
        </small>
        <h3 className="mt-3 font-extrabold">Backup &amp; Restore</h3>
        <small>
          {store.demo
            ? 'Exports contain only the demo worlds. Importing restores personal worlds and exits the demo.'
            : 'Your worlds are stored on this device. Keep a backup before clearing app data.'}
        </small>
        <button className="secondary" disabled={!!pending} onClick={download}>
          <Download size={18} />
          Export Worlds (.json)
        </button>
        <button className="secondary" disabled={!!pending} onClick={() => picker.current?.click()}>
          <Upload size={18} />
          Import Worlds (.json)
        </button>
        <input
          type="file"
          className="hidden"
          ref={picker}
          accept=".json,application/json"
          onChange={(e) => {
            const file = e.target.files?.[0]
            e.target.value = ''
            if (file) void load(file)
          }}
        />
        <p role="status" className="text-sm text-amber-100">
          {[store.error, message].filter(Boolean).join(' ')}
        </p>
        {pending && (
          <div className="flex gap-2">
            <button
              className="secondary"
              onClick={() => {
                setPending('')
                setMessage('')
              }}
            >
              Cancel
            </button>
            <button className="primary" onClick={() => restore(pending)}>
              Replace worlds
            </button>
          </div>
        )}
      </div>
    </Modal>
  )
}
