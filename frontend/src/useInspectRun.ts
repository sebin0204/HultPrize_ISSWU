import { useCallback, useEffect, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import type { InspectionResult } from './api/types'

export type RunPhase = 'input' | 'checking' | 'done'

// 단계 문구(상품 정보 확인 → 리뷰 분석 → 프로필 비교)를 넘기는 시점. 서버가 단계를 알려 주지 않아
// 시간으로만 넘기는 연출이다. 실제 소요 시간은 2.5~54초로 다르다 (docs/api.md AI 한도 참고).
const LINK_STEP_AT_MS = [2500, 8000]
// 캡처는 글자를 읽는 시간이 장수에 따라 길어진다 (실측: 1장 5~9초, 3장 7~14초, 글이 많은 5장 20~25초)
export const captureStepAtMs = (count: number) => [3000 + 4000 * count, 13000 + 4000 * count]
// 이 시간을 넘기면 멈춘 것이 아니라고 알려 준다
const SLOW_AT_MS = 60_000
// 완료 화면을 잠깐 보여 준 뒤 결과로 이동
const DONE_HOLD_MS = 1200

// 링크·캡처 검사가 함께 쓰는 진행 상태. 취소는 요청 자체를 중단(AbortController)한다.
export function useInspectRun() {
  const navigate = useNavigate()
  const [phase, setPhase] = useState<RunPhase>('input')
  const [activeStep, setActiveStep] = useState(0)
  const [slow, setSlow] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const abortRef = useRef<AbortController | null>(null)
  const timersRef = useRef<number[]>([])

  const clearTimers = () => {
    timersRef.current.forEach((t) => window.clearTimeout(t))
    timersRef.current = []
  }

  // 화면을 떠나면 진행 중이던 요청과 타이머를 정리한다
  useEffect(
    () => () => {
      abortRef.current?.abort()
      clearTimers()
    },
    [],
  )

  const start = useCallback(
    async (request: (signal: AbortSignal) => Promise<InspectionResult>, stepAtMs: number[] = LINK_STEP_AT_MS) => {
      const controller = new AbortController()
      abortRef.current = controller
      setError(null)
      setActiveStep(0)
      setSlow(false)
      setPhase('checking')
      timersRef.current = stepAtMs.map((ms, i) => window.setTimeout(() => setActiveStep(i + 1), ms))
      timersRef.current.push(window.setTimeout(() => setSlow(true), SLOW_AT_MS))
      try {
        const result = await request(controller.signal)
        clearTimers()
        setPhase('done')
        timersRef.current = [window.setTimeout(() => navigate(`/result/${result.inspectionId}`), DONE_HOLD_MS)]
      } catch (e) {
        clearTimers()
        // 사용자가 취소한 경우는 에러 없이 입력 화면으로 돌아간다
        if (e instanceof DOMException && e.name === 'AbortError') return
        setError(e)
        setPhase('input')
      }
    },
    [navigate],
  )

  const cancel = useCallback(() => {
    abortRef.current?.abort()
    clearTimers()
    setPhase('input')
  }, [])

  return { phase, activeStep, slow, error, start, cancel }
}
