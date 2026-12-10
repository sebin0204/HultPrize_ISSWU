import { ApiError } from '../api/client'
import type { Api } from '../api/index'
import type { InspectionResult, Profile } from '../api/types'
import { mockHistory, mockInspection, mockSuggestions } from './data'

const DELAY_MS = 600

// 취소(AbortSignal)되면 실제 fetch처럼 AbortError로 끝낸다
const wait = (signal?: AbortSignal, ms = DELAY_MS) =>
  new Promise<void>((resolve, reject) => {
    if (signal?.aborted) return reject(new DOMException('Aborted', 'AbortError'))
    const timer = setTimeout(resolve, ms)
    signal?.addEventListener('abort', () => {
      clearTimeout(timer)
      reject(new DOMException('Aborted', 'AbortError'))
    })
  })

let profile: Profile = { triggers: [], customNote: null, dailyImpact: null }
let purchased = false

// 백엔드 없이 화면을 만들기 위한 가짜 API. 응답 모양은 docs/api.md 예시 그대로다.
export const mockApi: Api = {
  async getProfile() {
    await wait()
    return profile
  },
  async saveProfile(next) {
    await wait()
    profile = next
    return profile
  },
  async inspectByUrl(url, signal) {
    // 분석이 오래 걸리는 화면(단계 표시)을 확인할 수 있게 링크 검사는 mock에서도 3초 기다린다
    await wait(signal, 3000)
    // 링크 형식이 아니면 백엔드처럼 에러를 돌려 FE 에러 화면을 시험할 수 있다
    if (!/^https?:\/\//.test(url)) throw new ApiError('INVALID_INPUT', '링크 형식이 잘못되었어요.', 400)
    if (!url.includes('29cm.co.kr'))
      throw new ApiError('UNSUPPORTED_SHOP', '아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.', 400)
    return withProfile({ ...mockInspection, source: 'URL' })
  },
  async inspectByCapture(_images, _name, signal) {
    await wait(signal, 3000)
    return withProfile({ ...mockInspection, source: 'CAPTURE', product: { ...mockInspection.product, url: null } })
  },
  async getInspection() {
    await wait()
    return withProfile({ ...mockInspection, purchased })
  },
  async listInspections() {
    await wait()
    return { inspections: mockHistory }
  },
  async markPurchased() {
    await wait()
    purchased = true
  },
  async submitWearReview() {
    await wait()
    return mockSuggestions
  },
}

// 프로필이 비어 있으면 DEFAULT(축 기준) 판정이 와야 한다는 규칙(api.md 1-4)을 mock에도 반영
function withProfile(result: InspectionResult): InspectionResult {
  if (profile.triggers.length > 0) return result
  return {
    ...result,
    summary: { ...result.summary, basis: 'DEFAULT' },
    highlightAxes: [],
  }
}
