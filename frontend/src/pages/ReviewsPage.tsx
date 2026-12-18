import { useCallback, useEffect, useMemo, useState, type FormEvent } from 'react'
import { api } from '../api'
import { getToken } from '../api/client'
import type { SharedReviewCard as Card, SharedReviewsPage, SharedReviewsQuery } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import ReviewFilterPanel from '../components/ReviewFilterPanel'
import { FilterChevron, SortChevron, WireSearchIcon } from '../components/icons'
import { SharedReviewCard } from '../components/SharedReview'
import { GARMENT_TYPE_LABEL, MATERIAL_FILTER_LABEL, MATERIALS } from '../constants/codes'
import { EMPTY_SHEET_FILTERS, type FilterTab, type SheetFilters } from '../reviewFilters'

// F-26·F-28 후기 공유 탭 (2차 와이어 '후기'). 공유된 후기를 최신순으로 20개씩 불러온다 (api.md 1-10).
// 상품 이름 검색(q), '나와 불편 요소가 비슷한 사람만 보기'·'잘 입은 옷만'은 바로 켜고 끄고,
// 옷 종류·소재·별점은 칩 아래로 펼쳐지는 목록에서 고른다. '관심 있을 것 같은 후기'는 같은 API를 similar=true로 부른다
const Q_MAX = 50
// 관심 후기 줄을 목록의 몇 번째 카드 뒤에 끼울지 (와이어: 카드 두 장 뒤)
const INTEREST_AFTER = 2
export default function ReviewsPage() {
  const [similar, setSimilar] = useState(false)
  const [qInput, setQInput] = useState('')
  const [q, setQ] = useState('')
  const [interest, setInterest] = useState<Card[]>([])
  const [nickname, setNickname] = useState<string | null>(null)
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

  // '관심 있을 것 같은 후기': 나와 비슷한 감각 후기의 첫 페이지. 쓸 수 없으면(게스트·빈 프로필) 숨긴다
  useEffect(() => {
    api
      .listSharedReviews({ page: 1, similar: true })
      .then((res) => setInterest(res.similarAvailable ? res.reviews : []))
      .catch(() => setInterest([]))
    if (getToken()) api.getMe().then((me) => setNickname(me.nickname)).catch(() => setNickname(null))
  }, [])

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
      ...(q ? { q } : {}),
      garmentType: filters.garment,
      material: filters.material,
      excludeMyMaterials: filters.excludeMine,
      ...(filters.minRating ? { minRating: filters.minRating } : {}),
    }),
    [similar, comfortable, filters, q],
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
  const togglePanel = (tab: FilterTab) => setSheetTab((cur) => (cur === tab ? null : tab))

  // 적용된 조건 한 줄 ('나와 비슷한 감각 · 니트 · 울 외 1 · 별점 4점 이상')
  const conditions = [
    q && `'${q}'`,
    similar && '나와 비슷한 감각',
    comfortable && '잘 입은 옷만',
    filters.garment.length > 0 && listLabel(filters.garment.map((g) => GARMENT_TYPE_LABEL[g])),
    filters.material.length > 0 && listLabel(filters.material.map((m) => MATERIAL_FILTER_LABEL[m])),
    filters.excludeMine && '싫은 소재 빼기',
    filters.minRating && `별점 ${filters.minRating}점 이상`,
  ].filter(Boolean) as string[]
  const materialCount = filters.material.length + (filters.excludeMine ? 1 : 0)
  const resetAll = () => {
    setQ('')
    setQInput('')
    setSimilar(false)
    setComfortable(false)
    setFilters(EMPTY_SHEET_FILTERS)
  }

  const search = (e: FormEvent) => {
    e.preventDefault()
    setQ(qInput.trim())
  }

  const interestRow = interest.length > 0 && (
    <section className="interest" aria-label="관심 있을 것 같은 후기">
      <h2>{nickname ? `${nickname}님이 ` : ''}관심 있을 것 같은 후기</h2>
      <div className="interest-scroll">
        {interest.map((r) => <SharedReviewCard key={r.reviewId} review={r} variant="interest" />)}
      </div>
    </section>
  )

  return (
    <div className="reviews-page">
      <header className="reviews-head">
        <h1>후기 공유</h1>
      </header>

      {/* 상품 이름 검색 (api.md 1-10 q, 50자까지) */}
      <form className="review-search" role="search" onSubmit={search}>
        <input
          type="search"
          value={qInput}
          maxLength={Q_MAX}
          placeholder="후기를 찾고 싶은 상품 키워드를 검색하세요"
          aria-label="상품 이름으로 후기 검색"
          onChange={(e) => setQInput(e.target.value)}
        />
        <button type="submit" aria-label="검색"><WireSearchIcon /></button>
      </form>

      {/* 게스트이거나 프로필이 비어 있으면 숨긴다 (similarAvailable) */}
      {similarAvailable && (
        <label className="similar-check">
          <input type="checkbox" checked={similar} onChange={(e) => setSimilar(e.target.checked)} />
          나와 불편 요소가 비슷한 사람만 보기
        </label>
      )}

      <div className="filter-row" role="toolbar" aria-label="후기 필터">
        <DropChip label="옷 종류" count={filters.garment.length} open={sheetTab === 'GARMENT'} onClick={() => togglePanel('GARMENT')} />
        <DropChip label="소재" count={materialCount} open={sheetTab === 'MATERIAL'} onClick={() => togglePanel('MATERIAL')} />
        <button type="button" className={`filter-chip${comfortable ? ' on' : ''}`} aria-pressed={comfortable} onClick={() => setComfortable(!comfortable)}>
          잘 입은 옷만
        </button>
        <DropChip label="별점" count={filters.minRating ? 1 : 0} open={sheetTab === 'RATING'} onClick={() => togglePanel('RATING')} />
      </div>

      {sheetTab && (
        <ReviewFilterPanel tab={sheetTab} filters={filters} myMaterials={myMaterials} onChange={setFilters} onClose={closeSheet} />
      )}

      <div className="filter-summary">
        <span>총 {total ?? '–'}개</span>
        {conditions.length > 0 && (
          <>
            <span className="filter-conditions">{conditions.join(' · ')}</span>
            <button type="button" className="link-underline" onClick={resetAll}>초기화</button>
          </>
        )}
        <span className="filter-sort">최신순 <SortChevron /></span>
      </div>

      <ErrorNotice error={error} />

      <div className="reviews-list">
        {reviews.slice(0, INTEREST_AFTER).map((r) => <SharedReviewCard key={r.reviewId} review={r} />)}
        {interestRow}
        {reviews.slice(INTEREST_AFTER).map((r) => <SharedReviewCard key={r.reviewId} review={r} />)}
        {!loading && !error && total === 0 && (
          <p className="empty">{conditions.length > 0 ? '조건에 맞는 후기가 없어요' : '아직 공유된 후기가 없어요'}</p>
        )}
        {loading && <p className="muted center">불러오는 중…</p>}
        {!loading && hasNext && (
          <button type="button" className="btn outline" onClick={() => void loadMore()}>후기 더 보기</button>
        )}
      </div>

    </div>
  )
}

function DropChip({ label, count, open, onClick }: { label: string; count: number; open: boolean; onClick: () => void }) {
  return (
    <button type="button" className={`filter-chip${count > 0 ? ' on' : ''}`} aria-expanded={open} aria-controls="review-filter-panel" onClick={onClick}>
      {count > 0 ? `${label} ${count}` : label}
      <FilterChevron up={open} />
    </button>
  )
}

// 둘 이상이면 '울 외 1'
function listLabel(labels: string[]): string {
  return labels.length > 1 ? `${labels[0]} 외 ${labels.length - 1}` : labels[0]
}
