// 코드 → 한글 라벨·촉감 설명은 이 파일 한 곳에서만 관리한다 (frontend/AGENTS.md).
// 라벨은 docs/codes.md 기준.
import type {
  AxisCode, BodyPart, DiscomfortCode, ErrorCode, GarmentType, MaterialCode, MaterialFilterCode, SensationCode, StructureCode,
  TriggerCode, Verdict, WearFeeling,
} from '../api/types'

export interface TriggerInfo {
  code: TriggerCode
  label: string
  type: 'MATERIAL' | 'STRUCTURE' | 'SENSATION'
  touch: string
}

// 순서와 촉감 한 줄은 12/9 와이어프레임(온보딩 소재 선택) 기준
export const MATERIALS: TriggerInfo[] = [
  { code: 'WOOL', label: '울', type: 'MATERIAL', touch: '까슬하고 따가움' },
  { code: 'LINEN', label: '린넨', type: 'MATERIAL', touch: '뻣뻣함' },
  { code: 'ACRYLIC', label: '아크릴', type: 'MATERIAL', touch: '까끌함·정전기' },
  { code: 'SPANDEX', label: '스판덱스', type: 'MATERIAL', touch: '압박감' },
  { code: 'ANGORA', label: '앙고라', type: 'MATERIAL', touch: '털 날림' },
  { code: 'BRUSHED', label: '기모', type: 'MATERIAL', touch: '털 빠짐·더움' },
  { code: 'POLYESTER', label: '폴리에스터', type: 'MATERIAL', touch: '땀이 차는 느낌' },
  { code: 'RAYON', label: '레이온', type: 'MATERIAL', touch: '몸에 달라붙음' },
  { code: 'NYLON', label: '나일론', type: 'MATERIAL', touch: '사각거림' },
]

// 라벨은 docs/codes.md 1-2, 1-3 표 기준
export const STRUCTURES: TriggerInfo[] = [
  { code: 'NECK_TAG', label: '제품 태그', type: 'STRUCTURE', touch: '목 뒤가 까슬해서 태그를 자르는 경우가 많아요' },
  { code: 'THICK_SEAM', label: '봉제선', type: 'STRUCTURE', touch: '안쪽 박음질이 거슬린다는 후기가 있어요' },
  { code: 'WAIST_BAND', label: '허리 고무줄', type: 'STRUCTURE', touch: '허리가 조이고 자국이 남는다는 후기가 있어요' },
  { code: 'CUFF_TIGHT', label: '소매 조임', type: 'STRUCTURE', touch: '손목이 조인다는 후기가 있어요' },
  { code: 'NECK_TIGHT', label: '넥라인 조임', type: 'STRUCTURE', touch: '목 부분이 답답하다는 후기가 있어요' },
  { code: 'BACK_PRINT', label: '프린트 뒷면', type: 'STRUCTURE', touch: '프린트 안쪽이 뻣뻣하다는 후기가 있어요' },
  { code: 'EMBELLISHMENT', label: '큐빅·단추', type: 'STRUCTURE', touch: '장식이 긁힌다는 후기가 있어요' },
  { code: 'PATCH_TRIM', label: '자수·와펜·레이스', type: 'STRUCTURE', touch: '자수·와펜·레이스가 배기거나 따갑다는 후기가 있어요' },
  { code: 'HEAVY_FABRIC', label: '무거운 옷', type: 'STRUCTURE', touch: '무겁다는 후기가 있어요' },
  { code: 'THICK_FABRIC', label: '두꺼운 옷', type: 'STRUCTURE', touch: '두껍다는 후기가 있어요' },
]

export const SENSATIONS: TriggerInfo[] = [
  { code: 'ROUGH_TEXTURE', label: '거친 소재', type: 'SENSATION', touch: '거칠고 까슬까슬하다는 후기가 있어요' },
  { code: 'PRICKLY_TEXTURE', label: '따가운 소재', type: 'SENSATION', touch: '따갑고 콕콕 찌른다는 후기가 있어요' },
  { code: 'CHAFING', label: '쓸림', type: 'SENSATION', touch: '살에 쓸린다는 후기가 있어요' },
  { code: 'STATIC', label: '정전기 나는 소재', type: 'SENSATION', touch: '정전기가 심하다는 후기가 있어요' },
  { code: 'STIFF', label: '뻣뻣한 소재', type: 'SENSATION', touch: '뻣뻣하고 빳빳하다는 후기가 있어요' },
  { code: 'WARM_FABRIC', label: '열감', type: 'SENSATION', touch: '덥고 땀이 찬다는 후기가 있어요' },
]

// 온보딩 '불편한 부분' 화면의 묶음 (디자인팀 합의, 칩 16개). 마이페이지 프로필 수정도 같은 묶음을 쓴다
export const DISCOMFORT_GROUPS: { title: string; codes: TriggerCode[] }[] = [
  { title: '소재 촉감', codes: ['ROUGH_TEXTURE', 'PRICKLY_TEXTURE', 'CHAFING', 'STATIC', 'STIFF'] },
  { title: '장식/부자재', codes: ['NECK_TAG', 'PATCH_TRIM', 'EMBELLISHMENT', 'BACK_PRINT', 'THICK_SEAM'] },
  { title: '무게/두께/열감', codes: ['HEAVY_FABRIC', 'THICK_FABRIC', 'WARM_FABRIC'] },
  { title: '압박감', codes: ['NECK_TIGHT', 'CUFF_TIGHT', 'WAIST_BAND'] },
]

export const TRIGGERS: TriggerInfo[] = [...MATERIALS, ...STRUCTURES, ...SENSATIONS]

export const AXIS_LABEL: Record<AxisCode, string> = {
  ROUGHNESS: '까슬거림',
  PRESSURE: '압박',
  WEIGHT: '무게',
  SEAM: '솔기/봉제',
  TAG: '태그/라벨',
  HEAT: '열감(통기)',
}

// 감각 점수 게이지의 축 순서
export const AXIS_ORDER: AxisCode[] = ['ROUGHNESS', 'PRESSURE', 'WEIGHT', 'SEAM', 'TAG', 'HEAT']

export const VERDICT_LABEL: Record<Verdict, string> = { SAFE: '안심', CAUTION: '주의', UNKNOWN: '확인 불가' }

// 착용 후기 첫 질문 (codes.md 4-1)
export const WEAR_FEELING_LABEL: Record<WearFeeling, string> = {
  COMFORTABLE: '잘 입었어요',
  UNCOMFORTABLE: '불편했어요',
}

// 후기 '어떤 점이 불편했나요?' 묶음 (codes.md 4-2). 코드와 라벨은 온보딩 '불편한 부분'과 같고 묶음 이름만 다르다
export const WEAR_DISCOMFORT_GROUPS: { title: string; codes: DiscomfortCode[] }[] = [
  { title: '촉감', codes: ['ROUGH_TEXTURE', 'PRICKLY_TEXTURE', 'CHAFING', 'STATIC', 'STIFF'] },
  { title: '옷 구조', codes: ['NECK_TAG', 'PATCH_TRIM', 'EMBELLISHMENT', 'BACK_PRINT', 'THICK_SEAM'] },
  { title: '무게·열감', codes: ['HEAVY_FABRIC', 'THICK_FABRIC', 'WARM_FABRIC'] },
  { title: '압박감', codes: ['NECK_TIGHT', 'CUFF_TIGHT', 'WAIST_BAND'] },
]
export const WEAR_DISCOMFORT_ORDER: DiscomfortCode[] = WEAR_DISCOMFORT_GROUPS.flatMap((g) => g.codes)

export const BODY_PART_LABEL: Record<BodyPart, string> = {
  NECK: '넥 라인', SHOULDER: '어깨', CHEST: '가슴·배', BACK: '등',
  ARM: '팔·소매', WAIST: '허리 라인', LEG: '다리', OTHER: '기타',
}

// 후기 화면에 보여 줄 순서. OTHER는 코드만 있고 화면에는 두지 않는다
// 후기 쓰기의 칩 순서. 와이어에 없던 '기타'(OTHER)는 맨 끝 (wireframe-v2-notes 5장)
export const BODY_PART_ORDER: BodyPart[] = ['NECK', 'SHOULDER', 'CHEST', 'BACK', 'ARM', 'WAIST', 'LEG', 'OTHER']

// 옷 종류 (codes.md 6장). 순서는 표 순서
export const GARMENT_TYPE_LABEL: Record<GarmentType, string> = {
  TOP: '상의', BOTTOM: '하의', DRESS: '원피스', OUTER: '아우터', SOCKS: '양말', HAT_GLOVE_SCARF: '모자·장갑·목도리', OTHER: '기타',
}
export const GARMENT_TYPE_ORDER: GarmentType[] = ['TOP', 'BOTTOM', 'DRESS', 'OUTER', 'SOCKS', 'HAT_GLOVE_SCARF', 'OTHER']

// 후기 탭 소재 필터 (codes.md 8장). 순서는 표 순서
export const MATERIAL_FILTER_LABEL: Record<MaterialFilterCode, string> = {
  COTTON: '면', LINEN: '린넨', POLYESTER: '폴리에스터', NYLON: '나일론', RAYON: '레이온', WOOL: '울',
  CASHMERE: '캐시미어', ACRYLIC: '아크릴', SPANDEX: '스판덱스', ANGORA: '앙고라', BRUSHED: '기모',
}
export const MATERIAL_FILTER_ORDER: MaterialFilterCode[] = ['COTTON', 'LINEN', 'POLYESTER', 'NYLON', 'RAYON', 'WOOL', 'CASHMERE', 'ACRYLIC', 'SPANDEX', 'ANGORA', 'BRUSHED']

// 쇼핑몰 (codes.md 7장). 목록에 없는 값은 코드를 그대로 보여 준다
export const SHOP_LABEL: Record<string, string> = { '29CM': '29CM' }

// 닉네임 규칙 (api.md 1-8): 앞뒤 공백을 자르고 2~10자
export const NICKNAME_MIN = 2
export const NICKNAME_MAX = 10

// 서버가 message를 주지만, 네트워크 오류처럼 서버 응답이 없을 때 쓸 기본 문구
export const ERROR_FALLBACK: Record<ErrorCode | 'NETWORK', string> = {
  INVALID_INPUT: '요청 형식이 잘못되었어요.',
  UNSUPPORTED_SHOP: '아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.',
  NOT_FOUND: '찾을 수 없어요.',
  CRAWL_FAILED: '상품 페이지를 가져오지 못했어요. 캡처로 검사해 주세요.',
  ANALYSIS_FAILED: '분석에 실패했어요. 잠시 후 다시 시도해 주세요.',
  UNAUTHORIZED: '로그인이 만료되었어요. 다시 로그인해 주세요.',
  INVALID_CREDENTIALS: '이메일 또는 비밀번호가 맞지 않아요',
  EMAIL_DUPLICATED: '이미 가입된 이메일이에요',
  NETWORK: '서버에 연결하지 못했어요.',
}

export function triggerLabel(code: string): string {
  return TRIGGERS.find((t) => t.code === code)?.label ?? code
}

export type { MaterialCode, SensationCode, StructureCode }
