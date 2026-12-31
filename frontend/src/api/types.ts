// docs/codes.md, docs/api.md를 그대로 옮긴 타입. 값이 바뀌면 문서를 먼저 고치고 여기를 맞춘다.

export type MaterialCode =
  | 'WOOL' | 'ANGORA' | 'ACRYLIC' | 'POLYESTER' | 'NYLON'
  | 'LINEN' | 'SPANDEX' | 'BRUSHED' | 'RAYON'

export type StructureCode =
  | 'NECK_TAG' | 'THICK_SEAM' | 'WAIST_BAND' | 'CUFF_TIGHT' | 'NECK_TIGHT'
  | 'BACK_PRINT' | 'EMBELLISHMENT' | 'PATCH_TRIM' | 'HEAVY_FABRIC' | 'THICK_FABRIC'

export type SensationCode =
  | 'ROUGH_TEXTURE' | 'PRICKLY_TEXTURE' | 'CHAFING' | 'STATIC' | 'STIFF' | 'WARM_FABRIC'

export type TriggerCode = MaterialCode | StructureCode | SensationCode

export type AxisCode = 'ROUGHNESS' | 'PRESSURE' | 'WEIGHT' | 'SEAM' | 'TAG' | 'HEAT'

// UNKNOWN(확인 불가)은 판단할 정보를 읽지 못한 항목 (api.md 1-4 '확인 불가')
export type Verdict = 'SAFE' | 'CAUTION' | 'UNKNOWN'
export type JudgeBasis = 'PROFILE' | 'DEFAULT'
export type EvidenceSource = 'PRODUCT' | 'REVIEW'
export type InspectionSource = 'URL' | 'CAPTURE'

// 착용 후기 첫 질문 (codes.md 4-1)
export type WearFeeling = 'COMFORTABLE' | 'UNCOMFORTABLE'
// 후기 불편 항목: 1장의 STRUCTURE·SENSATION 코드 16개. 소재 코드는 쓰지 않는다 (codes.md 4-2)
export type DiscomfortCode = StructureCode | SensationCode
export type BodyPart =
  | 'NECK' | 'SHOULDER' | 'CHEST' | 'BACK' | 'ARM' | 'WAIST' | 'LEG' | 'OTHER'

// 옷 종류 (codes.md 6장). AI가 분류하지 못한 상품은 null이고, 후기 탭 필터에서는 OTHER로 본다
export type GarmentType =
  | 'TOP' | 'BOTTOM' | 'DRESS' | 'OUTER' | 'SOCKS' | 'HAT_GLOVE_SCARF' | 'OTHER'

// 후기 탭 소재 필터 (codes.md 8장). 감각 프로필의 소재 코드와는 별개 목록
export type MaterialFilterCode =
  | 'COTTON' | 'LINEN' | 'POLYESTER' | 'NYLON' | 'RAYON' | 'WOOL' | 'CASHMERE' | 'ACRYLIC' | 'SPANDEX' | 'ANGORA' | 'BRUSHED'

// 쇼핑몰 (codes.md 7장). 지금은 29CM 하나
export type ShopCode = string

export type ErrorCode =
  | 'INVALID_INPUT' | 'UNSUPPORTED_SHOP' | 'NOT_FOUND' | 'CRAWL_FAILED' | 'ANALYSIS_FAILED'
  | 'UNAUTHORIZED' | 'INVALID_CREDENTIALS' | 'EMAIL_DUPLICATED'

// ---- docs/api.md 1-1 감각 프로필
export interface Profile {
  triggers: TriggerCode[]
  // 온보딩 '나만의 기준'(최대 200자), '일상 영향'(1~5). 판정에는 쓰이지 않고, 값이 없어도 null로 보낸다
  customNote: string | null
  dailyImpact: number | null
}

// ---- 1-4 검사 결과 객체
export interface Evidence {
  source: EvidenceSource
  text: string
}

export interface Material {
  // codes.md에 없는 소재(예: 면)는 code가 null이고 label은 AI가 읽은 이름이다 (api.md 1-4)
  code: MaterialCode | null
  label: string
  // 비율을 모르는 소재는 null
  percent: number | null
}

export interface ResultItem {
  // basis가 DEFAULT이면 체크 항목이 아니라 축 코드가 온다 (api.md 1-4)
  code: TriggerCode | AxisCode
  label: string
  verdict: Verdict
  evidences: Evidence[]
  // PROFILE 판정의 안심 항목에서 '안심이 문제없음이 아니라 찾지 못함'일 때의 안내 문구. 그 외에는 null (api.md 1-4)
  note: string | null
  // 프로필에 없지만 내 기준 축(점수 3 이상)에서 탐지돼 주의로 더해진 항목이면 그 축 코드. 그 외에는 null (api.md 1-4)
  relatedAxis: AxisCode | null
}

// 이 검사에 남긴 착용 후기 (api.md 1-4 wearReview). 보낼 때(1-7)와 같은 값에 otherCode, createdAt이 더해짐
export interface WearReview {
  feeling: WearFeeling
  // 안 골랐으면 빈 배열
  discomforts: DiscomfortCode[]
  // '그 외' 직접 입력. 없으면 null
  otherText: string | null
  // 직접 입력을 AI가 16개 중 하나로 분류한 것. 맞는 게 없거나 분류 전·실패면 null (api.md 1-7, 2-4)
  otherCode: DiscomfortCode | null
  bodyParts: BodyPart[]
  // 나만 보는 메모
  // 후기 글. 공유를 켜면 다른 사람에게 보임 (api.md 1-7)
  content: string | null
  rating: number | null
  createdAt: string
  // 지금 공유 중인지, 지금 공유를 켤 수 있는지(로그인 + 링크 검사) (api.md 1-7 '후기 공유')
  shared: boolean
  shareable: boolean
}

// 내 착용 기록의 한 줄 (api.md 1-9). 후기 값 규칙은 1-4 wearReview와 같고, 상품명·사진은 그 검사의 값
export interface WearReviewListItem extends WearReview {
  inspectionId: number
  productName: string | null
  imageUrl: string | null
}

export interface InspectionResult {
  inspectionId: number
  source: InspectionSource
  createdAt: string
  product: {
    // 캡처에서 상품명을 못 읽고 입력한 이름도 없으면 null (빈 문자열일 수도 있음). 화면에는 displayProductName으로 보여 준다
    name: string | null
    // 캡처 검사에서는 없을 수 있음 (api.md에 명시 없음, 백엔드 확인 필요)
    url: string | null
    imageUrl: string | null
    // 링크가 29CM이면 "29CM", 캡처 검사는 null
    shopName: string | null
    materials: Material[]
  }
  // reviewCount: 수집한 리뷰 수. 캡처 검사는 null
  summary: { basis: JudgeBasis; safeCount: number; cautionCount: number; unknownCount: number; reviewCount: number | null }
  items: ResultItem[]
  axisScores: Record<AxisCode, number>
  highlightAxes: AxisCode[]
  purchased: boolean
  // 후기를 안 썼으면 null. 백엔드가 아직 이 필드를 안 주면 undefined라 화면에서는 둘 다 '없음'으로 본다
  wearReview: WearReview | null
  // 이 상품에 공유된 후기 요약과 미리보기 2개 (api.md 1-4). 캡처 검사는 null
  // 결과지 '타인 후기' 탭에 쓸 상품 키와 개수. 목록은 1-11로 따로 불러옴
  sharedReviews: (SharedReviewSummary & { shop: ShopCode; productId: number }) | null
}

// ---- 1-10 후기 탭 목록, 1-11 옷별 후기
export interface SharedReviewCard {
  reviewId: number
  // 작성자의 지금 닉네임
  nickname: string
  mine: boolean
  // 보는 사람과 쓴 사람의 감각 프로필에 같은 코드가 있으면 true (내 후기·게스트·빈 프로필은 false)
  similarSense: boolean
  rating: number | null
  feeling: WearFeeling
  discomforts: DiscomfortCode[]
  otherCode: DiscomfortCode | null
  bodyParts: BodyPart[]
  // 작성자가 공유한 후기 글. 없으면 null
  content: string | null
  createdAt: string
  product: {
    shop: ShopCode
    productId: number
    name: string | null
    // 쇼핑몰 + 상품 번호로 만든 기본 링크
    url: string
    imageUrl: string | null
    garmentType: GarmentType | null
    materials: Material[]
  }
}

export interface SharedReviewSummary {
  totalCount: number
  comfortableCount: number
  uncomfortableCount: number
  // 불편 후기에서 많이 나온 항목 3개까지
  topDiscomforts: { code: DiscomfortCode; count: number }[]
  // 나와 비슷한 감각인 사람 수 (나는 제외). 게스트·빈 프로필이면 null
  similarCount: number | null
}

export interface SharedReviewsQuery {
  page: number
  similar?: boolean
  comfortable?: boolean
  garmentType?: GarmentType[]
  material?: MaterialFilterCode[]
  excludeMyMaterials?: boolean
  minRating?: 3 | 4
  // 상품 이름 검색 (50자까지)
  q?: string
}

export interface SharedReviewsPage {
  totalCount: number
  page: number
  hasNext: boolean
  // 게스트이거나 프로필이 비어 있으면 false. 이때 '나와 비슷한 감각' 필터를 숨긴다
  similarAvailable: boolean
  reviews: SharedReviewCard[]
}

export interface ProductSharedReviews {
  summary: SharedReviewSummary
  page: number
  hasNext: boolean
  similarAvailable: boolean
  reviews: SharedReviewCard[]
}

// ---- 1-5 검사 기록
export interface HistoryItem {
  inspectionId: number
  productName: string | null
  imageUrl: string | null
  safeCount: number
  cautionCount: number
  unknownCount: number
  purchased: boolean
  wearReviewed: boolean
  createdAt: string
}

// ---- 1-7 착용 후기
// COMFORTABLE이면 discomforts·otherText·bodyParts를 보내면 400. UNCOMFORTABLE이면 discomforts와 otherText 중
// 하나는 있어야 한다 (api.md 1-7). 나머지는 선택
export interface WearReviewRequest {
  feeling: WearFeeling
  discomforts?: DiscomfortCode[]
  // 앞뒤 공백을 자르고 100자 이하
  otherText?: string
  bodyParts?: BodyPart[]
  // 최대 500자
  // 후기 글. 500자. 공유를 켜면 다른 사람에게 보임
  content?: string
  // 1~5
  rating?: number
  // 후기 공유. 안 보내면 false. 로그인 + 링크 검사일 때만 켤 수 있다 (api.md 1-7)
  shared?: boolean
}

export interface ProfileSuggestion {
  code: TriggerCode
  label: string
  reason: string
}

export interface WearReviewResponse {
  profileSuggestions: ProfileSuggestion[]
}

// ---- 0-3 에러 응답
// ---- docs/api.md 1-8 회원가입·로그인
// 비밀번호 확인 칸은 FE에서만 비교하고 서버로 보내지 않는다
export interface SignupRequest {
  nickname: string
  email: string
  password: string
}

export interface LoginRequest {
  email: string
  password: string
}

export interface AuthUser {
  nickname: string
  email: string
}

export interface AuthResponse {
  accessToken: string
  user: AuthUser
}

export interface ErrorBody {
  code: ErrorCode
  message: string
  // UNSUPPORTED_SHOP에서 알려진 쇼핑몰일 때만 있음 (api.md 0-3)
  shopName?: string
}
