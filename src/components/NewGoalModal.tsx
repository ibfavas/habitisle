import { useState } from 'react'
import { Dumbbell, Flower2, Orbit, Sprout, Target } from 'lucide-react'
import type { Category, Close, Duration } from '../types/habit.ts'
import { categories, durations } from '../types/habit.ts'
import { useHabitStore } from '../store/useHabitStore.ts'
import { Reminder } from './Reminder.tsx'
import { Modal } from './Modal.tsx'

const icons = { fitness: Dumbbell, focus: Target, mindfulness: Flower2, custom: Orbit }
export const durationLabels = {
  '30d': '30 days',
  '60d': '60 days',
  '90d': '90 days',
  '1y': '1 year',
  endless: 'Endless',
}

export function NewGoalModal({ close }: { close: Close }) {
  const { demo, createGoal } = useHabitStore()
  const [time, setTime] = useState<string>()
  const [title, setTitle] = useState('')
  const [category, setCategory] = useState<Category>('fitness')
  const [duration, setDuration] = useState<Duration>('30d')
  return (
    <Modal title="New Goal" close={close}>
      <form
        className="grid gap-5"
        onSubmit={(event) => {
          event.preventDefault()
          if (!title.trim()) return
          createGoal(title, category, duration, time)
          close()
        }}
      >
        <label>
          Goal title
          <input
            required
            autoComplete="off"
            value={title}
            placeholder="e.g. Morning walks"
            maxLength={80}
            className="mt-2"
            onChange={(e) => setTitle(e.target.value.replace(/[\u2028\u2029]/g, ''))}
          />
        </label>
        <fieldset>
          <legend>Category</legend>
          <div className="grid grid-cols-2 gap-2">
            {categories.map((item) => {
              const Icon = icons[item]
              return (
                <button
                  className="choice capitalize"
                  key={item}
                  type="button"
                  aria-pressed={category === item}
                  onClick={() => setCategory(item)}
                >
                  <Icon size={18} />
                  {item}
                </button>
              )
            })}
          </div>
        </fieldset>
        <fieldset>
          <legend>Duration</legend>
          <div className="flex flex-wrap gap-2">
            {durations.map((d) => (
              <button
                key={d}
                type="button"
                className="choice grow"
                aria-pressed={duration === d}
                onClick={() => setDuration(d)}
              >
                {durationLabels[d]}
              </button>
            ))}
          </div>
          <small className="mt-2 block">
            {duration === '1y'
              ? 'Four seasons, 90 days each.'
              : duration === 'endless'
                ? 'A new island every 90 days.'
                : 'One island, one tile per day.'}
          </small>
        </fieldset>
        <Reminder time={time} change={setTime} />
        {demo && <small>Creating a goal will leave Demo Mode and return to your personal worlds.</small>}
        <button className="primary" disabled={!title.trim()}>
          <Sprout />
          Create island
        </button>
      </form>
    </Modal>
  )
}
