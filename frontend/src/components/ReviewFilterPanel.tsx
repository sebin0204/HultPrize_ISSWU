import { useEffect } from 'react'
import { GARMENT_TYPE_LABEL, GARMENT_TYPE_ORDER, MATERIAL_FILTER_LABEL, MATERIAL_FILTER_ORDER } from '../constants/codes'
import type { FilterTab, SheetFilters } from '../reviewFilters'

// F-28 후기 탭 필터 (2차 와이어 '후기'). 칩을 누르면 칩 줄 바로 아래에 노란 목록이 펼쳐지고,
// 고르는 즉시 목록에 반영된다. 같은 칩을 다시 누르거나 Esc를 누르면 접힌다. 초기화는 목록 위 요약 줄에 있다
const RATINGS: [3 | 4, string][] = [[4, '4점 이상'], [3, '3점 이상']]

interface Props {
  tab: FilterTab
  filters: SheetFilters
  // 내 프로필의 소재 이름들. 비어 있으면 '내가 싫은 소재 빼기'를 쓸 수 없다. 불러오는 중이면 null
  myMaterials: string[] | null
  onChange: (next: SheetFilters) => void
  onClose: () => void
}

function toggled<T>(list: T[], value: T): T[] {
  return list.includes(value) ? list.filter((v) => v !== value) : [...list, value]
}

export default function ReviewFilterPanel({ tab, filters, myMaterials, onChange, onClose }: Props) {
  const noMyMaterials = myMaterials !== null && myMaterials.length === 0

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onClose])

  return (
    <div className="filter-panel" id="review-filter-panel" role="group" aria-label={tab === 'GARMENT' ? '옷 종류' : tab === 'MATERIAL' ? '소재' : '별점'}>
      {tab === 'GARMENT' &&
        GARMENT_TYPE_ORDER.map((g) => (
          <label key={g} className="filter-check">
            <input type="checkbox" checked={filters.garment.includes(g)} onChange={() => onChange({ ...filters, garment: toggled(filters.garment, g) })} />
            {GARMENT_TYPE_LABEL[g]}
          </label>
        ))}

      {tab === 'MATERIAL' && (
        <>
          <label className="filter-exclude">
            <span>
              <b>내가 싫은 소재 빼기</b>
              <span className="caption">
                {myMaterials === null
                  ? '내 기준을 불러오는 중…'
                  : noMyMaterials
                    ? '프로필에 싫은 소재가 없어요'
                    : `${myMaterials.join(', ')}이 들어간 옷과 소재를 모르는 옷을 빼요`}
              </span>
            </span>
            <input
              type="checkbox"
              role="switch"
              aria-label="내가 싫은 소재 빼기"
              className="switch"
              checked={filters.excludeMine && !noMyMaterials}
              disabled={myMaterials === null || noMyMaterials}
              onChange={(e) => onChange({ ...filters, excludeMine: e.target.checked })}
            />
          </label>
          {MATERIAL_FILTER_ORDER.map((m) => (
            <label key={m} className="filter-check">
              <input type="checkbox" checked={filters.material.includes(m)} onChange={() => onChange({ ...filters, material: toggled(filters.material, m) })} />
              {MATERIAL_FILTER_LABEL[m]}
            </label>
          ))}
        </>
      )}

      {tab === 'RATING' && (
        <>
          {RATINGS.map(([value, label]) => (
            <label key={value} className="filter-check">
              <input
                type="checkbox"
                checked={filters.minRating === value}
                onChange={() => onChange({ ...filters, minRating: filters.minRating === value ? null : value })}
              />
              {label}
            </label>
          ))}
          <p className="caption">별점을 남기지 않은 후기는 빠져요.</p>
        </>
      )}
    </div>
  )
}
