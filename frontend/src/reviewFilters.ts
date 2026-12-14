import type { GarmentType, MaterialFilterCode } from './api/types'

// 후기 탭 필터 선택 창(⑤)의 값 (api.md 1-10)
export type FilterTab = 'GARMENT' | 'MATERIAL' | 'RATING'

export interface SheetFilters {
  garment: GarmentType[]
  material: MaterialFilterCode[]
  // 내 프로필의 소재가 들어간 옷과 소재를 읽지 못한 옷을 뺀다 (api.md 1-10 excludeMyMaterials)
  excludeMine: boolean
  minRating: 3 | 4 | null
}

export const EMPTY_SHEET_FILTERS: SheetFilters = { garment: [], material: [], excludeMine: false, minRating: null }
