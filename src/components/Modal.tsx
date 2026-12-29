import { useLayoutEffect, useRef } from 'react'
import type { ReactNode } from 'react'
import { X } from 'lucide-react'
import type { Close } from '../types/habit.ts'

export function Modal({
  title,
  close,
  children,
  placement,
}: {
  title: string
  close: Close
  children: ReactNode
  placement?: 'sheet' | 'dropdown'
}) {
  const ref = useRef<HTMLDialogElement>(null)
  useLayoutEffect(() => {
    const dialog = ref.current!
    dialog.showModal()
    return () => dialog.close()
  }, [])
  return (
    <dialog
      ref={ref}
      className={placement}
      aria-labelledby="panel-title"
      onCancel={close}
      onClick={(event) => {
        if (event.target === ref.current) close()
      }}
    >
      <section className="panel">
        <header className="flex items-center justify-between gap-3 mb-5">
          <h2 id="panel-title">{title}</h2>
          <button aria-label="Close" className="icon-button" onClick={close}>
            <X size={20} />
          </button>
        </header>
        {children}
      </section>
    </dialog>
  )
}
