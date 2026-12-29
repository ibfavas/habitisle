import { useState } from 'react'
import type { Close, DayTile, Status } from '../types/habit.ts'
import { useHabitStore } from '../store/useHabitStore.ts'
import { Modal } from './Modal.tsx'
import { Note, Outcomes } from './CheckInDock.tsx'

export function TileInspectorSheet({ tile, close }: { tile: DayTile; close: Close }) {
  const [status, setStatus] = useState<Status>(tile.status)
  const [note, setNote] = useState(tile.note)
  const log = useHabitStore((s) => s.log)
  return (
    <Modal title={`Day ${tile.index + 1}`} close={close} placement="sheet">
      <div className="grid gap-4">
        <div className="flex gap-3 items-center">
          <span className={`badge ${tile.status}`}>{tile.status}</span>
          <small>
            {tile.date
              ? new Date(tile.date + 'T12:00').toLocaleDateString(undefined, { dateStyle: 'long' })
              : 'No check-in yet'}
          </small>
        </div>
        <Outcomes value={status} onPick={setStatus} />
        <Note value={note} onChange={setNote} />
        <button
          disabled={status === 'unlogged'}
          className="primary"
          onClick={() => {
            if (status !== 'unlogged') log(tile.index, status, note)
            close()
          }}
        >
          {tile.status === 'unlogged' ? 'Log day' : 'Save changes'}
        </button>
      </div>
    </Modal>
  )
}
