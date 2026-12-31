import { ApiError, getToken } from '../api/client'
import type { Api } from '../api/index'
import type { AxisCode, InspectionResult, Profile, ResultItem, SharedReviewCard, SharedReviewSummary, WearReview } from '../api/types'
import { AXIS_LABEL, AXIS_ORDER, MATERIALS, NICKNAME_MAX, NICKNAME_MIN } from '../constants/codes'
import { mockHistory, mockInspection, mockSharedReviews, mockSuggestions } from './data'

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
// 기록 목록. 삭제하면 여기서 빠진다 (새로고침하면 처음으로)
let history = [...mockHistory]
// 남긴 후기. 결과를 다시 불러올 때 wearReview로 돌려준다 (api.md 1-4)
// 처음에는 기록의 '린넨 셔츠'(후기 남김)에 잘 입음 후기 하나가 있다
const reviews = new Map<number, WearReview>([
  [9, { feeling: 'COMFORTABLE', discomforts: [], otherText: null, otherCode: null, bodyParts: [], content: '하루 종일 편했음', rating: 5, createdAt: '2026-12-08T18:20:00', shared: false, shareable: true }],
])

// 가짜 계정. 처음부터 demo@itchless.kr / demo1234 (닉네임 잇슈)로 로그인할 수 있다.
// 가입한 계정은 새로고침하면 사라진다
const users = new Map<string, { nickname: string; password: string }>([
  ['demo@itchless.kr', { nickname: '잇슈', password: 'demo1234' }],
])
const MOCK_TOKEN_PREFIX = 'mock-token:'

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
      throw new ApiError(
        'UNSUPPORTED_SHOP', '아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.', 400,
        url.includes('musinsa.com') ? '무신사' : undefined,
      )
    return withProfile({ ...mockInspection, source: 'URL' })
  },
  async inspectByCapture(_images, _name, signal) {
    await wait(signal, 3000)
    return withProfile(asCapture(mockInspection))
  },
  async getInspection(id) {
    await wait()
    // 목업 결과는 하나뿐이라 내용은 같고, 후기는 주소의 검사 번호로 남긴 것을 돌려준다
    const product = mockInspection.product
    const forThis = mockSharedReviews.filter((r) => r.product.url === 'https://www.29cm.co.kr/products/2245061')
    return withProfile({
      ...mockInspection,
      purchased,
      wearReview: reviews.get(id) ?? null,
      sharedReviews: product.url ? { shop: '29CM', productId: 2245061, ...summarize(forThis) } : null,
    })
  },
  async listInspections() {
    await wait()
    return { inspections: history }
  },
  async deleteInspection(id) {
    await wait()
    // 없는 기록이면 서버처럼 404 (api.md 1-5). 구매 표시·착용 후기도 같이 지운다
    if (!history.some((h) => h.inspectionId === id)) throw new ApiError('NOT_FOUND', '검사 기록을 찾을 수 없어요', 404)
    history = history.filter((h) => h.inspectionId !== id)
    reviews.delete(id)
  },
  async submitWearReview(id, review) {
    await wait()
    // 같은 검사에 후기를 두 번 보내면 서버처럼 400을 돌려 FE 에러 표시를 시험할 수 있다 (api.md 1-7)
    if (reviews.has(id)) throw new ApiError('INVALID_INPUT', '이미 후기를 남긴 검사예요', 400)
    // 서버와 같은 규칙으로 400을 낸다 (api.md 1-7)
    const discomforts = [...new Set(review.discomforts ?? [])]
    const otherText = review.otherText?.trim() || null
    const bodyParts = review.bodyParts ?? []
    if (review.feeling === 'COMFORTABLE' && (discomforts.length > 0 || otherText || bodyParts.length > 0))
      throw new ApiError('INVALID_INPUT', '요청 형식이 잘못되었어요.', 400)
    if (review.feeling === 'UNCOMFORTABLE' && discomforts.length === 0 && !otherText)
      throw new ApiError('INVALID_INPUT', '요청 형식이 잘못되었어요.', 400)
    if (otherText && otherText.length > 100) throw new ApiError('INVALID_INPUT', '요청 형식이 잘못되었어요.', 400)
    // 후기를 남기면 자동으로 구매 완료가 된다 (api.md 1-6, 1-7)
    purchased = true
    history = history.map((h) => (h.inspectionId === id ? { ...h, purchased: true, wearReviewed: true } : h))
    reviews.set(id, {
      feeling: review.feeling,
      discomforts,
      otherText,
      // AI 분류는 목업에서 하지 않는다 (실제로도 실패하면 null)
      otherCode: null,
      bodyParts,
      content: review.content ?? null,
      rating: review.rating ?? null,
      createdAt: new Date().toISOString().slice(0, 19),
      // 게스트는 공유할 수 없다 (서버는 401)
      shared: Boolean(review.shared && getToken()),
      shareable: getToken() !== null,
    })
    // 잘 입었어요는 프로필 제안이 없고, 불편했어요면 제안 팝업을 시험할 수 있다
    return review.feeling === 'COMFORTABLE' ? { profileSuggestions: [] } : mockSuggestions
  },
  async listWearReviews() {
    await wait()
    // 남긴 시각 최신순 (api.md 1-9). 상품명은 기록 목록에서 찾고, 없으면 목업 결과의 이름을 쓴다
    const list = [...reviews].map(([inspectionId, review]) => {
      const row = history.find((h) => h.inspectionId === inspectionId)
      return {
        ...review,
        inspectionId,
        productName: row ? row.productName : mockInspection.product.name,
        imageUrl: row ? row.imageUrl : mockInspection.product.imageUrl,
      }
    })
    return { reviews: list.sort((a, b) => b.createdAt.localeCompare(a.createdAt)) }
  },
  async setWearReviewShared(id, shared) {
    await wait(undefined, 300)
    const review = reviews.get(id)
    if (!review) throw new ApiError('NOT_FOUND', '착용 후기를 찾을 수 없어요', 404)
    if (shared && !review.shareable) throw new ApiError('INVALID_INPUT', '캡처로 검사한 옷은 공유할 수 없어요', 400)
    reviews.set(id, { ...review, shared })
    return { shared }
  },
  async listSharedReviews(q) {
    await wait()
    const mine = new Set(profile.triggers)
    const myMaterials = MATERIALS.filter((m) => mine.has(m.code)).map((m) => m.code as string)
    const similarAvailable = getToken() !== null && profile.triggers.length > 0
    const list = mockSharedReviews.filter((r) => {
      if (q.similar && similarAvailable && !r.similarSense) return false
      if (q.comfortable && r.feeling !== 'COMFORTABLE') return false
      if (q.garmentType?.length && !q.garmentType.includes(r.product.garmentType ?? 'OTHER')) return false
      const codes: (string | null)[] = r.product.materials.map((m) => m.code ?? (m.label === '면' ? 'COTTON' : null))
      if (q.material?.length && !q.material.some((m) => codes.includes(m))) return false
      if (q.excludeMyMaterials && (codes.length === 0 || codes.some((c) => c && myMaterials.includes(c)))) return false
      if (q.minRating && (r.rating ?? 0) < q.minRating) return false
      return true
    })
    return page(list, q.page, { similarAvailable, totalCount: list.length })
  },
  async listProductSharedReviews(shop, productId, pageNo) {
    await wait()
    const list = mockSharedReviews.filter((r) => r.product.shop === shop && r.product.productId === productId)
    const similarAvailable = getToken() !== null && profile.triggers.length > 0
    return { ...page(list, pageNo, { similarAvailable }), summary: summarize(list) }
  },
  async updateNickname(nickname) {
    await wait(undefined, 300)
    const key = getToken()?.replace(MOCK_TOKEN_PREFIX, '') ?? ''
    const user = users.get(key)
    if (!user) throw new ApiError('UNAUTHORIZED', '', 401)
    const next = nickname.trim()
    if (next.length < NICKNAME_MIN || next.length > NICKNAME_MAX) throw new ApiError('INVALID_INPUT', '닉네임은 2~10자로 입력해 주세요', 400)
    user.nickname = next
    return { nickname: next, email: key }
  },
  async signup({ nickname, email, password }) {
    await wait()
    const key = email.trim().toLowerCase()
    if (users.has(key)) throw new ApiError('EMAIL_DUPLICATED', '이미 가입된 이메일이에요', 409)
    users.set(key, { nickname: nickname.trim(), password })
    return { accessToken: MOCK_TOKEN_PREFIX + key, user: { nickname: nickname.trim(), email: key } }
  },
  async login({ email, password }) {
    await wait()
    const key = email.trim().toLowerCase()
    const user = users.get(key)
    if (!user || user.password !== password)
      throw new ApiError('INVALID_CREDENTIALS', '이메일 또는 비밀번호가 맞지 않아요', 401)
    return { accessToken: MOCK_TOKEN_PREFIX + key, user: { nickname: user.nickname, email: key } }
  },
  async getMe() {
    await wait(undefined, 200)
    const key = getToken()?.replace(MOCK_TOKEN_PREFIX, '') ?? ''
    const user = users.get(key)
    if (!user) throw new ApiError('UNAUTHORIZED', '', 401)
    return { nickname: user.nickname, email: key }
  },
}

const PAGE_SIZE = 20
function page<T extends object>(list: SharedReviewCard[], pageNo: number, extra: T) {
  return { ...extra, page: pageNo, hasNext: list.length > pageNo * PAGE_SIZE, reviews: list.slice((pageNo - 1) * PAGE_SIZE, pageNo * PAGE_SIZE) }
}

// 1-11 요약: 많이 나온 불편 항목 3개, 비슷한 감각 수
function summarize(list: SharedReviewCard[]): SharedReviewSummary {
  const counts = new Map<string, number>()
  list.forEach((r) => new Set([...r.discomforts, ...(r.otherCode ? [r.otherCode] : [])]).forEach((c) => counts.set(c, (counts.get(c) ?? 0) + 1)))
  const comfortableCount = list.filter((r) => r.feeling === 'COMFORTABLE').length
  return {
    totalCount: list.length,
    comfortableCount,
    uncomfortableCount: list.length - comfortableCount,
    topDiscomforts: [...counts].sort((a, b) => b[1] - a[1]).slice(0, 3).map(([code, count]) => ({ code: code as SharedReviewSummary['topDiscomforts'][number]['code'], count })),
    similarCount: getToken() !== null && profile.triggers.length > 0 ? list.filter((r) => r.similarSense).length : null,
  }
}

// 캡처 검사: 쇼핑몰·리뷰 수·링크가 없고, 안심 항목의 안내 문구는 '캡처' 기준이다 (api.md 1-4)
function asCapture(result: InspectionResult): InspectionResult {
  const items = result.items.map((item) => ({
    ...item,
    note: item.note ? item.note.replace('상품 정보와 리뷰에서', '캡처에서').replace('리뷰에서', '캡처에서') : null,
  }))
  return {
    ...result,
    source: 'CAPTURE',
    product: { ...result.product, url: null, shopName: null },
    sharedReviews: null,
    summary: { ...result.summary, reviewCount: null },
    items,
  }
}

// 축 점수가 이 값 이상이면 주의 (BE의 DEFAULT 판정 기준)
const WARN_FROM = 3
// DEFAULT 판정의 주의 항목 근거로 보여 줄, 축과 관련된 mock 항목 코드
const AXIS_EVIDENCE_FROM: Partial<Record<AxisCode, string>> = { ROUGHNESS: 'WOOL', TAG: 'NECK_TAG' }

// 프로필이 비어 있으면 DEFAULT(축 기준) 판정이 와야 한다는 규칙(api.md 1-4)을 mock에도 반영.
// 이때 items의 code는 체크 항목이 아니라 6개 축 코드이고, 점수 3 이상이 주의다.
function withProfile(result: InspectionResult): InspectionResult {
  if (profile.triggers.length > 0) return result
  const items = AXIS_ORDER.map((axis): ResultItem => {
    const caution = (result.axisScores[axis] ?? 0) >= WARN_FROM
    const from = AXIS_EVIDENCE_FROM[axis]
    return {
      code: axis,
      label: AXIS_LABEL[axis],
      verdict: caution ? 'CAUTION' : 'SAFE',
      evidences: caution ? (result.items.find((i) => i.code === from)?.evidences ?? []) : [],
      note: null,
      relatedAxis: null,
    }
  }).sort((a, b) => Number(b.verdict === 'CAUTION') - Number(a.verdict === 'CAUTION'))
  const cautionCount = items.filter((i) => i.verdict === 'CAUTION').length
  return {
    ...result,
    items,
    // 일반 기준(DEFAULT)에는 확인 불가가 없다 (wireframe-v2-notes 4장)
    summary: { ...result.summary, basis: 'DEFAULT', safeCount: items.length - cautionCount, cautionCount, unknownCount: 0 },
    highlightAxes: [],
  }
}
