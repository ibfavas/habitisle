import { Bell } from 'lucide-react'

export function Reminder({ time, change }: { time?: string; change: (time?: string) => void }) {
  return (
    <div>
      <button
        type="button"
        className="list-button w-full"
        role="switch"
        aria-checked={!!time}
        onClick={() => change(time ? undefined : '08:00')}
      >
        <Bell size={18} />
        Daily Reminder Time
        <span className="toggle" />
      </button>
      {time && (
        <div className="mt-2 flex items-center gap-3">
          <input
            className="max-w-36"
            type="time"
            required
            value={time}
            aria-label="Reminder time"
            onChange={(e) => {
              if (e.target.validity.valid) change(e.target.value)
            }}
          />
          <small>Saved in local time. Notifications will be available in the Android app.</small>
        </div>
      )}
    </div>
  )
}
