import { useCallback, useEffect, useMemo, useState } from 'react'
import { api } from '../api'
import type { SharedReviewCard as Card, SharedReviewsPage, SharedReviewsQuery } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import ReviewFilterSheet from '../components/ReviewFilterSheet'
import { SharedReviewCard } from '../components/SharedReview'
import { GARMENT_TYPE_LABEL, MATERIAL_FILTER_LABEL, MATERIALS } from '../constants/codes'
import { EMPTY_SHEET_FILTERS, type FilterTab, type SheetFilters } from '../reviewFilters'

// F-26·F-28 후기 탭 (와이어프레임 ②·⑥). 공유된 후기를 최신순으로 20개씩 불러온다 (api.md 1-10).
// '나와 비슷한 감각'·'잘 입은 옷만'은 바로 켜고 끄고, 옷 종류·소재·별점은 아래에서 올라오는 창(⑤)에서 고른다
export default function ReviewsPage() {
  const [similar, setSimilar] = useState(false)
  const [comfortable, setComfortable] = useState(false)
  const [filters, setFilters] = useState<SheetFilters>(EMPTY_SHEET_FILTERS)
  const [sheetTab, setSheetTab] = useState<FilterTab | null>(null)
  const [reviews, setReviews] = useState<Card[]>([])
  const [total, setTotal] = useState<number | null>(null)
  const [page, setPage] = useState(1)
  const [hasNext, setHasNext] = useState(false)
  const [similarAvailable, setSimilarAvailable] = useState(false)
  // 첫 페이지를 어떤 조건으로 불러왔는지 / 실패했는지. 지금 조건과 다르면 불러오는 중이다
  const [loadedFor, setLoadedFor] = useState<object | null>(null)
  const [failed, setFailed] = useState<{ for: object; error: unknown } | null>(null)
  const [loadingMore, setLoadingMore] = useState(false)
  const [moreError, setMoreError] = useState<unknown>(null)
  // 내 프로필의 싫은 소재 이름. '내가 싫은 소재 빼기' 안내에 쓴다 (불러오는 중이면 null)
  const [myMaterials, setMyMaterials] = useState<string[] | null>(null)

  useEffect(() => {
    api
      .getProfile()
      .then((p) => setMyMaterials(MATERIALS.filter((m) => p.triggers.includes(m.code)).map((m) => m.label)))
      .catch(() => setMyMaterials([]))
  }, [])

  // 지금 고른 조건 (페이지 번호 빼고). 바뀌면 1페이지부터 다시 불러온다
  const baseQuery = useMemo<Omit<SharedReviewsQuery, 'page'>>(
    () => ({
      similar,
      comfortable,
      garmentType: filters.garment,
      material: filters.material,
      excludeMyMaterials: filters.excludeMine,
      ...(filters.minRating ? { minRating: filters.minRating } : {}),
    }),
    [similar, comfortable, filters],
  )

  const apply = useCallback((res: SharedReviewsPage, append: boolean) => {
    setReviews((prev) => (append ? [...prev, ...res.reviews] : res.reviews))
    setTotal(res.totalCount)
    setPage(res.page)
    setHasNext(res.hasNext)
    setSimilarAvailable(res.similarAvailable)
    // 비슷한 감각을 쓸 수 없게 되면(로그아웃 등) 켜 둔 필터도 끈다
    if (!res.similarAvailable) setSimilar(false)
  }, [])

  useEffect(() => {
    // 조건을 빨리 바꾸면 늦게 온 이전 응답은 버린다
    let stale = false
    api
      .listSharedReviews({ ...baseQuery, page: 1 })
      .then((res) => {
        if (stale) return
        apply(res, false)
        setLoadedFor(baseQuery)
      })
      .catch((error) => {
        if (!stale) setFailed({ for: baseQuery, error })
      })
    return () => {
      stale = true
    }
  }, [baseQuery, apply])

  const loadMore = async () => {
    setLoadingMore(true)
    setMoreError(null)
    try {
      apply(await api.listSharedReviews({ ...baseQuery, page: page + 1 }), true)
    } catch (e) {
      setMoreError(e)
    } finally {
      setLoadingMore(false)
    }
  }

  const firstError = failed?.for === baseQuery ? failed.error : null
  const loading = loadingMore || (loadedFor !== baseQuery && !firstError)
  const error = firstError ?? moreError

  const closeSheet = useCallback(() => setSheetTab(null), [])

  // 적용된 조건 한 줄 ('나와 비슷한 감각 · 니트 · 울 외 1 · 별점 4점 이상')
  const conditions = [
    similar && '나와 비슷한 감각',
    comfortable && '잘 입은 옷만',
    filters.garment.length > 0 && listLabel(filters.garment.map((g) => GARMENT_TYPE_LABEL[g])),
    filters.material.length > 0 && listLabel(filters.material.map((m) => MATERIAL_FILTER_LABEL[m])),
    filters.excludeMine && '싫은 소재 빼기',
    filters.minRating && `별점 ${filters.minRating}점 이상`,
  ].filter(Boolean) as string[]
  const materialCount = filters.material.length + (filters.excludeMine ? 1 : 0)
  const resetAll = () => {
    setSimilar(false)
    setComfortable(false)
    setFilters(EMPTY_SHEET_FILTERS)
  }

  return (
    <div className="reviews-page">
      <header className="reviews-head">
        <h1>후기</h1>
        <p className="caption">감각이 비슷한 사람들이 직접 입어 본 옷이에요</p>
      </header>

      <div className="filter-row" role="toolbar" aria-label="후기 필터">
        {similarAvailable && (
          <button type="button" className={`filter-chip toggle${similar ? ' on' : ''}`} aria-pressed={similar} onClick={() => setSimilar(!similar)}>
            나와 비슷한 감각
          </button>
        )}
        <button type="button" className={`filter-chip toggle${comfortable ? ' on' : ''}`} aria-pressed={comfortable} onClick={() => setComfortable(!comfortable)}>
          잘 입은 옷만
        </button>
        <DropChip label="옷 종류" count={filters.garment.length} onClick={() => setSheetTab('GARMENT')} />
        <DropChip label="소재" count={materialCount} onClick={() => setSheetTab('MATERIAL')} />
        <DropChip label="별점" count={filters.minRating ? 1 : 0} onClick={() => setSheetTab('RATING')} />
      </div>

      <div className="filter-summary">
        <span>후기 {total ?? '–'}개</span>
        {conditions.length > 0 && (
          <>
            <span className="filter-conditions">{conditions.join(' · ')}</span>
            <button type="button" className="link-underline" onClick={resetAll}>초기화</button>
          </>
        )}
      </div>

      <ErrorNotice error={error} />

      <div className="reviews-list">
        {reviews.map((r) => <SharedReviewCard key={r.reviewId} review={r} />)}
        {!loading && !error && total === 0 && (
          <p className="empty">{conditions.length > 0 ? '조건에 맞는 후기가 없어요' : '아직 공유된 후기가 없어요'}</p>
        )}
        {loading && <p className="muted center">불러오는 중…</p>}
        {!loading && hasNext && (
          <button type="button" className="btn outline" onClick={() => void loadMore()}>후기 더 보기</button>
        )}
      </div>

      {sheetTab && (
        <ReviewFilterSheet
          initialTab={sheetTab}
          filters={filters}
          myMaterials={myMaterials}
          onApply={(next) => {
            setFilters(next)
            setSheetTab(null)
          }}
          onClose={closeSheet}
        />
      )}
    </div>
  )
}

function DropChip({ label, count, onClick }: { label: string; count: number; onClick: () => void }) {
  return (
    <button type="button" className={`filter-chip${count > 0 ? ' on' : ''}`} onClick={onClick}>
      {count > 0 ? `${label} ${count}` : label} <span aria-hidden="true">⌄</span>
    </button>
  )
}

// 둘 이상이면 '울 외 1'
function listLabel(labels: string[]): string {
  return labels.length > 1 ? `${labels[0]} 외 ${labels.length - 1}` : labels[0]
}
