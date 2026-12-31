import { ERROR_FALLBACK } from '../constants/codes'
import type { ErrorBody, ErrorCode } from './types'

// API 주소는 환경변수 VITE_API_BASE_URL (frontend/.env.example 참고).
// 값이 없으면 개발 서버(npm run dev)는 로컬 백엔드, 운영 빌드는 같은 주소의 /api (Caddy가 백엔드로 연결)
const BASE_URL: string = import.meta.env.VITE_API_BASE_URL ?? (import.meta.env.DEV ? 'http://localhost:8080' : '')

// true면 백엔드 없이 src/mocks의 가짜 데이터로 동작, false면 실제 서버.
// 값이 없으면 개발 서버는 mock, 운영 빌드는 실제 서버 (운영 빌드가 가짜 데이터로 나가는 것을 막음)
const MOCK_ENV = import.meta.env.VITE_USE_MOCK
export const USE_MOCK: boolean = MOCK_ENV === undefined || MOCK_ENV === '' ? import.meta.env.DEV : MOCK_ENV !== 'false'

const GUEST_ID_KEY = 'itchless.guestId'
const TOKEN_KEY = 'itchless.accessToken'
let memoryGuestId: string | null = null
let memoryToken: string | null | undefined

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

// 게스트 UUID를 새로 만든다. 로그아웃할 때와, 가입으로 지금 게스트가 계정에 이어 붙었을 때 쓴다 (api.md 0-2)
export function resetGuestId(): void {
  memoryGuestId = null
  try {
    localStorage.removeItem(GUEST_ID_KEY)
  } catch {
    // 저장소 접근 불가: 다음 getGuestId에서 새로 만든다
  }
  getGuestId()
}

// 로그인·가입으로 받은 JWT (api.md 1-8). 리프레시 토큰은 없고, 만료되면 일반 API가 401을 준다
export function getToken(): string | null {
  if (memoryToken !== undefined) return memoryToken
  try {
    memoryToken = localStorage.getItem(TOKEN_KEY)
  } catch {
    memoryToken = null
  }
  return memoryToken
}

export function setToken(token: string | null): void {
  memoryToken = token
  try {
    if (token) localStorage.setItem(TOKEN_KEY, token)
    else localStorage.removeItem(TOKEN_KEY)
  } catch {
    // 저장 실패는 무시 (이 탭이 열려 있는 동안만 로그인 유지)
  }
}

// 일반 API가 401 UNAUTHORIZED를 주면 토큰을 지우고 이 함수를 부른다. App이 로그인 화면으로 보내는 함수를 넣는다
let onUnauthorized: () => void = () => {}
export function setUnauthorizedHandler(handler: () => void): void {
  onUnauthorized = handler
}

export class ApiError extends Error {
  code: ErrorCode | 'NETWORK'
  status: number
  // UNSUPPORTED_SHOP에서 알려진 쇼핑몰일 때만 있는 이름 (api.md 0-3)
  shopName?: string

  constructor(code: ErrorCode | 'NETWORK', message: string, status: number, shopName?: string) {
    super(message)
    this.name = 'ApiError'
    this.code = code
    this.status = status
    this.shopName = shopName
  }
}

interface FetchOptions extends RequestInit {
  // 가입·로그인 요청: 토큰을 붙이지 않고 X-Guest-Id를 보낸다. 401은 로그인 실패라 로그인 화면으로 보내지 않는다
  authRequest?: boolean
}

export async function apiFetch<T>(path: string, options: FetchOptions = {}): Promise<T> {
  const { authRequest = false, ...init } = options
  const headers = new Headers(init.headers)
  // 토큰이 있으면 토큰 기준, 없으면 X-Guest-Id 기준으로 사용자를 정한다 (api.md 0-2).
  // 가입할 때 X-Guest-Id를 같이 보내야 가입 전 온보딩·검사 기록이 새 계정으로 옮겨 간다
  const token = authRequest ? null : getToken()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  else headers.set('X-Guest-Id', getGuestId())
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
    const code = body.code ?? (res.status === 401 ? 'UNAUTHORIZED' : 'INVALID_INPUT')
    // 만료·위조된 토큰: 토큰을 지우고 로그인 화면으로 (api.md 0-2)
    if (res.status === 401 && code === 'UNAUTHORIZED' && !authRequest) {
      setToken(null)
      onUnauthorized()
    }
    // 요청 전체가 50MB를 넘으면 웹 서버(Caddy)가 JSON이 아닌 413을 준다
    if (res.status === 413 && !body.message) body.message = '캡처 용량이 너무 커요. 장수를 줄여서 다시 올려 주세요.'
    throw new ApiError(code, body.message || ERROR_FALLBACK[code] || ERROR_FALLBACK.INVALID_INPUT, res.status, body.shopName)
  }

  if (res.status === 204) return undefined as T
  return (await res.json()) as T
}
