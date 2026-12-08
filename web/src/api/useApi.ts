import { useCallback, useEffect, useRef, useState } from 'react'

export type ApiState<T> =
  | { status: 'loading'; data: null; error: null }
  | { status: 'success'; data: T; error: null }
  | { status: 'error'; data: null; error: unknown }

export type ApiResult<T> = ApiState<T> & { reload: () => void }

type Settled<T> = { request: string; state: ApiState<T> }

const LOADING = { status: 'loading', data: null, error: null } as const

// Runs `load` on mount and again whenever `key` changes (e.g. `trending:${window}:${page}`),
// aborting the request it supersedes. `load` should only read values that are encoded in `key`.
export function useApi<T>(key: string, load: (signal: AbortSignal) => Promise<T>): ApiResult<T> {
  const [attempt, setAttempt] = useState(0)
  const [settled, setSettled] = useState<Settled<T> | null>(null)
  const loadRef = useRef(load)
  const request = `${key}#${attempt}`

  useEffect(() => {
    loadRef.current = load
  })

  useEffect(() => {
    const controller = new AbortController()
    loadRef.current(controller.signal).then(
      (data) => {
        if (!controller.signal.aborted) {
          setSettled({ request, state: { status: 'success', data, error: null } })
        }
      },
      (error: unknown) => {
        if (!controller.signal.aborted) {
          setSettled({ request, state: { status: 'error', data: null, error } })
        }
      },
    )
    return () => controller.abort()
  }, [request])

  const reload = useCallback(() => setAttempt((value) => value + 1), [])
  // A settled result only counts for the request that produced it; anything else is still loading.
  const state = settled?.request === request ? settled.state : LOADING

  return { ...state, reload }
}
