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

export type Verdict = 'SAFE' | 'CAUTION'
export type JudgeBasis = 'PROFILE' | 'DEFAULT'
export type EvidenceSource = 'PRODUCT' | 'REVIEW'
export type InspectionSource = 'URL' | 'CAPTURE'

export type WearFeedback = 'TICKLISH' | 'PRICKLY' | 'TIGHT' | 'COMFORTABLE'
export type BodyPart =
  | 'NECK' | 'SHOULDER' | 'CHEST' | 'BACK' | 'ARM' | 'WAIST' | 'LEG' | 'OTHER'

export type ErrorCode =
  | 'INVALID_INPUT' | 'UNSUPPORTED_SHOP' | 'NOT_FOUND' | 'CRAWL_FAILED' | 'ANALYSIS_FAILED'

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
  code: MaterialCode
  label: string
  percent: number
}

export interface ResultItem {
  // basis가 DEFAULT이면 체크 항목이 아니라 축 코드가 온다 (api.md 1-4)
  code: TriggerCode | AxisCode
  label: string
  verdict: Verdict
  evidences: Evidence[]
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
    materials: Material[]
  }
  summary: { basis: JudgeBasis; safeCount: number; cautionCount: number }
  items: ResultItem[]
  axisScores: Record<AxisCode, number>
  highlightAxes: AxisCode[]
  purchased: boolean
}

// ---- 1-5 검사 기록
export interface HistoryItem {
  inspectionId: number
  productName: string | null
  imageUrl: string | null
  safeCount: number
  cautionCount: number
  purchased: boolean
  wearReviewed: boolean
  createdAt: string
}

// ---- 1-7 착용 후기
export interface WearReviewRequest {
  feedbacks: WearFeedback[]
  bodyParts: BodyPart[]
  memo: string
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
export interface ErrorBody {
  code: ErrorCode
  message: string
}
