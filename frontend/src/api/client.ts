import { ERROR_FALLBACK } from '../constants/codes'
import type { ErrorBody, ErrorCode } from './types'

// API 주소는 환경변수 VITE_API_BASE_URL (frontend/.env.example 참고)
const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? 'http://localhost:8080'

// true(기본): 백엔드 없이 src/mocks의 가짜 데이터로 동작. 실제 서버를 쓰려면 VITE_USE_MOCK=false
export const USE_MOCK: boolean = import.meta.env.VITE_USE_MOCK !== 'false'

const GUEST_ID_KEY = 'itchless.guestId'
let memoryGuestId: string | null = null

// 첫 실행 때 UUID를 만들어 저장하고, 모든 요청의 X-Guest-Id 헤더에 보낸다 (docs/api.md 0-2).
// 저장소를 못 쓰는 환경에서는 이 탭이 열려 있는 동안만 같은 값을 쓴다.
export function getGuestId(): string {
  if (memoryGuestId) return memoryGuestId
  try {
    const saved = localStorage.getItem(GUEST_ID_KEY)
    if (saved) {
      memoryGuestId = saved
      return saved
    }
  } catch {
    // 저장소 접근 불가: 아래에서 새로 만든다
  }
  const id = crypto.randomUUID()
  memoryGuestId = id
  try {
    localStorage.setItem(GUEST_ID_KEY, id)
  } catch {
    // 저장 실패는 무시
  }
  return id
}

export class ApiError extends Error {
  code: ErrorCode | 'NETWORK'
  status: number

  constructor(code: ErrorCode | 'NETWORK', message: string, status: number) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
  }
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers)
  headers.set('X-Guest-Id', getGuestId())
  // FormData(캡처 업로드)는 브라우저가 Content-Type을 직접 정해야 한다
  if (init.body && !(init.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }

  let res: Response
  try {
    res = await fetch(`${BASE_URL}${path}`, { ...init, headers })
  } catch (e) {
    // 화면에서 취소(AbortController)한 요청은 에러 화면을 띄우지 않도록 그대로 넘긴다
    if (e instanceof DOMException && e.name === 'AbortError') throw e
    throw new ApiError('NETWORK', ERROR_FALLBACK.NETWORK, 0)
  }

  if (!res.ok) {
    let body: Partial<ErrorBody> = {}
    try {
      body = (await res.json()) as Partial<ErrorBody>
    } catch {
      // 본문이 JSON이 아니면 기본 문구를 쓴다
    }
    const code = body.code ?? 'INVALID_INPUT'
    throw new ApiError(code, body.message ?? ERROR_FALLBACK[code], res.status)
  }

  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}
