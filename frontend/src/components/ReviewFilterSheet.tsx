import { useEffect, useRef, useState } from 'react'
import { GARMENT_TYPE_LABEL, GARMENT_TYPE_ORDER, MATERIAL_FILTER_LABEL, MATERIAL_FILTER_ORDER } from '../constants/codes'
import { EMPTY_SHEET_FILTERS, type FilterTab, type SheetFilters } from '../reviewFilters'

// F-28 후기 탭 필터 (와이어프레임 ⑤). 칩을 누르면 아래에서 올라오고, 위쪽 탭으로 옷 종류 / 소재 / 별점을 오간다.
// 고른 값은 '적용'을 눌러야 목록에 반영된다. '초기화'는 이 창의 세 탭을 모두 비운다


const TABS: [FilterTab, string][] = [['GARMENT', '옷 종류'], ['MATERIAL', '소재'], ['RATING', '별점']]
const RATINGS: [3 | 4, string][] = [[4, '4점 이상'], [3, '3점 이상']]

interface Props {
  initialTab: FilterTab
  filters: SheetFilters
  // 내 프로필의 소재 이름들. 비어 있으면 '내가 싫은 소재 빼기'를 쓸 수 없다. 불러오는 중이면 null
  myMaterials: string[] | null
  onApply: (next: SheetFilters) => void
  onClose: () => void
}

function toggled<T>(list: T[], value: T): T[] {
  return list.includes(value) ? list.filter((v) => v !== value) : [...list, value]
}

export default function ReviewFilterSheet({ initialTab, filters, myMaterials, onApply, onClose }: Props) {
  const [tab, setTab] = useState<FilterTab>(initialTab)
  const [draft, setDraft] = useState<SheetFilters>(filters)
  const applyRef = useRef<HTMLButtonElement>(null)
  const noMyMaterials = myMaterials !== null && myMaterials.length === 0

  // 열려 있는 동안 뒤 화면이 스크롤되지 않게 하고, Esc로 닫는다
  useEffect(() => {
    applyRef.current?.focus()
    const prev = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') onClose() }
    window.addEventListener('keydown', onKey)
    return () => {
      document.body.style.overflow = prev
      window.removeEventListener('keydown', onKey)
    }
  }, [onClose])

  return (
    <div className="sheet-backdrop" onClick={onClose}>
      <div className="sheet filter-sheet" role="dialog" aria-modal="true" aria-label="후기 필터" onClick={(e) => e.stopPropagation()}>
        <i className="sheet-handle" aria-hidden="true" />
        <div className="filter-tabs" role="tablist">
          {TABS.map(([key, label]) => (
            <button key={key} type="button" role="tab" aria-selected={tab === key} className={tab === key ? 'on' : ''} onClick={() => setTab(key)}>
              {label}
            </button>
          ))}
        </div>

        <div className="filter-body" role="tabpanel">
          {tab === 'GARMENT' && (
            <div className="filter-options">
              {GARMENT_TYPE_ORDER.map((g) => (
                <label key={g} className="filter-check">
                  <input type="checkbox" checked={draft.garment.includes(g)} onChange={() => setDraft({ ...draft, garment: toggled(draft.garment, g) })} />
                  {GARMENT_TYPE_LABEL[g]}
                </label>
              ))}
            </div>
          )}

          {tab === 'MATERIAL' && (
            <>
              <div className="filter-exclude">
                <label className="share-head">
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
                    checked={draft.excludeMine && !noMyMaterials}
                    disabled={myMaterials === null || noMyMaterials}
                    onChange={(e) => setDraft({ ...draft, excludeMine: e.target.checked })}
                  />
                </label>
              </div>
              <div className="filter-options">
                {MATERIAL_FILTER_ORDER.map((m) => (
                  <label key={m} className="filter-check">
                    <input type="checkbox" checked={draft.material.includes(m)} onChange={() => setDraft({ ...draft, material: toggled(draft.material, m) })} />
                    {MATERIAL_FILTER_LABEL[m]}
                  </label>
                ))}
              </div>
            </>
          )}

          {tab === 'RATING' && (
            <div className="filter-options single">
              {RATINGS.map(([value, label]) => (
                <label key={value} className="filter-check">
                  <input
                    type="checkbox"
                    checked={draft.minRating === value}
                    onChange={() => setDraft({ ...draft, minRating: draft.minRating === value ? null : value })}
                  />
                  <span className="review-stars" aria-hidden="true">{'★'.repeat(value)}</span> {label}
                </label>
              ))}
              <p className="caption">별점을 남기지 않은 후기는 빠져요.</p>
            </div>
          )}
        </div>

        <div className="sheet-actions">
          <button type="button" className="btn outline" onClick={() => setDraft(EMPTY_SHEET_FILTERS)}>초기화</button>
          <button ref={applyRef} type="button" className="btn" onClick={() => onApply(noMyMaterials ? { ...draft, excludeMine: false } : draft)}>적용</button>
        </div>
      </div>
    </div>
  )
}
