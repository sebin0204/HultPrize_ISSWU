// 코드 → 한글 라벨·촉감 설명은 이 파일 한 곳에서만 관리한다 (frontend/AGENTS.md).
// 라벨은 docs/codes.md 기준.
import type {
  AxisCode, BodyPart, ErrorCode, MaterialCode, StructureCode, TriggerCode, Verdict, WearFeedback,
} from '../api/types'

export interface TriggerInfo {
  code: TriggerCode
  label: string
  type: 'MATERIAL' | 'STRUCTURE'
  touch: string
}

// 순서와 촉감 한 줄은 12/9 와이어프레임(온보딩 소재 선택) 기준
export const MATERIALS: TriggerInfo[] = [
  { code: 'WOOL', label: '울', type: 'MATERIAL', touch: '까슬하고 따가움' },
  { code: 'LINEN', label: '린넨', type: 'MATERIAL', touch: '뻣뻣함' },
  { code: 'ACRYLIC', label: '아크릴', type: 'MATERIAL', touch: '보풀·정전기' },
  { code: 'SPANDEX', label: '스판덱스', type: 'MATERIAL', touch: '압박감' },
  { code: 'ANGORA', label: '앙고라', type: 'MATERIAL', touch: '털 날림' },
  { code: 'BRUSHED', label: '기모', type: 'MATERIAL', touch: '털 빠짐·더움' },
  { code: 'POLYESTER', label: '폴리에스터', type: 'MATERIAL', touch: '땀이 차는 느낌' },
  { code: 'RAYON', label: '레이온', type: 'MATERIAL', touch: '몸에 달라붙음' },
  { code: 'NYLON', label: '나일론', type: 'MATERIAL', touch: '사각거림' },
]

export const STRUCTURES: TriggerInfo[] = [
  { code: 'NECK_TAG', label: '목 뒤 태그', type: 'STRUCTURE', touch: '목 뒤가 까슬해서 태그를 자르는 경우가 많아요' },
  { code: 'THICK_SEAM', label: '두꺼운 솔기', type: 'STRUCTURE', touch: '안쪽 박음질이 거슬린다는 후기가 있어요' },
  { code: 'WAIST_BAND', label: '허리 고무줄', type: 'STRUCTURE', touch: '허리가 조이고 자국이 남는다는 후기가 있어요' },
  { code: 'CUFF_TIGHT', label: '소매 조임', type: 'STRUCTURE', touch: '손목이 조인다는 후기가 있어요' },
  { code: 'BACK_PRINT', label: '프린트 뒷면', type: 'STRUCTURE', touch: '프린트 안쪽이 뻣뻣하다는 후기가 있어요' },
  { code: 'EMBELLISHMENT', label: '큐빅·장식', type: 'STRUCTURE', touch: '장식이 긁힌다는 후기가 있어요' },
  { code: 'HEAVY_FABRIC', label: '무겁고 두꺼운 옷', type: 'STRUCTURE', touch: '무겁고 두껍다는 후기가 있어요' },
]

// 온보딩 '불편한 부분' 화면의 묶음. 와이어프레임의 칩 중 현재 코드에 대응되는 것만 넣었다.
// 와이어프레임에는 있지만 코드가 없는 칩(거친·따가운·마찰력 있는·정전기 나는·뻣뻣한 소재, 열감, 짧은 옷,
// 넥라인 조임)은 코드 추가가 정해진 뒤에 넣는다.
export const DISCOMFORT_GROUPS: { title: string; codes: StructureCode[] }[] = [
  { title: '장식/부자재 촉감', codes: ['NECK_TAG', 'THICK_SEAM', 'BACK_PRINT', 'EMBELLISHMENT'] },
  { title: '무게/두께/길이', codes: ['HEAVY_FABRIC'] },
  { title: '압박감', codes: ['WAIST_BAND', 'CUFF_TIGHT'] },
]

export const TRIGGERS: TriggerInfo[] = [...MATERIALS, ...STRUCTURES]

export const AXIS_LABEL: Record<AxisCode, string> = {
  ROUGHNESS: '까슬거림',
  PRESSURE: '압박',
  WEIGHT: '무게',
  SEAM: '솔기/봉제',
  TAG: '태그/라벨',
  HEAT: '열감(통기)',
}

// 육각형 차트 축 순서
export const AXIS_ORDER: AxisCode[] = ['ROUGHNESS', 'PRESSURE', 'WEIGHT', 'SEAM', 'TAG', 'HEAT']

export const VERDICT_LABEL: Record<Verdict, string> = { SAFE: '안심', CAUTION: '주의' }

export const WEAR_FEEDBACK_LABEL: Record<WearFeedback, string> = {
  TICKLISH: '간지러웠음',
  PRICKLY: '따가웠음',
  TIGHT: '조였음',
  COMFORTABLE: '잘 입음',
}

export const BODY_PART_LABEL: Record<BodyPart, string> = {
  NECK: '목', SHOULDER: '어깨', CHEST: '가슴·배', BACK: '등',
  ARM: '팔·소매', WAIST: '허리', LEG: '다리', OTHER: '기타',
}

// 서버가 message를 주지만, 네트워크 오류처럼 서버 응답이 없을 때 쓸 기본 문구
export const ERROR_FALLBACK: Record<ErrorCode | 'NETWORK', string> = {
  INVALID_INPUT: '요청 형식이 잘못되었어요.',
  UNSUPPORTED_SHOP: '아직 지원하지 않는 쇼핑몰이에요. 캡처로 검사해 주세요.',
  NOT_FOUND: '찾을 수 없어요.',
  CRAWL_FAILED: '상품 페이지를 가져오지 못했어요. 캡처로 검사해 주세요.',
  ANALYSIS_FAILED: '분석에 실패했어요. 잠시 후 다시 시도해 주세요.',
  NETWORK: '서버에 연결하지 못했어요.',
}

export function triggerLabel(code: string): string {
  return TRIGGERS.find((t) => t.code === code)?.label ?? code
}

export type { MaterialCode, StructureCode }
