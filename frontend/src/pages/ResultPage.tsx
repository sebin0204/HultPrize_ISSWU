import { useCallback, useEffect, useRef, useState } from 'react'
import { useLocation, useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult, ResultItem, Verdict } from '../api/types'
import AxisGauge from '../components/AxisGauge'
import DeleteConfirm from '../components/DeleteConfirm'
import ErrorNotice from '../components/ErrorNotice'
import FabricLibrary from '../components/FabricLibrary'
import OtherReviewsTab from '../components/OtherReviewsTab'
import { BookmarkIcon, ItemChevron } from '../components/icons'
import WearReviewSheet from '../components/WearReviewSheet'
import { AXIS_LABEL, SHOP_LABEL } from '../constants/codes'
import { displayProductName } from '../productName'

// 상품 결과지 (2차 와이어 '검사 결과1', '검사 결과1-1'). 탭: 검사 결과 / 타인 후기.
// F-08, F-09 요약과 근거 카드(접고 펼침), F-13·F-14 감각 점수(wireframe-v2-notes 4장: 유지), 맨 아래 원단 알아보기.
export default function ResultPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [result, setResult] = useState<InspectionResult | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [tab, setTab] = useState<'RESULT' | 'OTHERS'>('RESULT')
  const [reviewOpen, setReviewOpen] = useState(false)
  const closeReview = useCallback(() => setReviewOpen(false), [])
  const [menuOpen, setMenuOpen] = useState(false)
  const [confirmDelete, setConfirmDelete] = useState(false)
  const closeDelete = useCallback(() => setConfirmDelete(false), [])
  const menuRef = useRef<HTMLDivElement>(null)

  // ⋯ 메뉴는 바깥을 누르거나 Esc를 누르면 닫는다
  useEffect(() => {
    if (!menuOpen) return
    const onDown = (e: PointerEvent) => { if (!menuRef.current?.contains(e.target as Node)) setMenuOpen(false) }
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape') setMenuOpen(false) }
    document.addEventListener('pointerdown', onDown)
    window.addEventListener('keydown', onKey)
    return () => {
      document.removeEventListener('pointerdown', onDown)
      window.removeEventListener('keydown', onKey)
    }
  }, [menuOpen])

  // 검사 내역의 '후기 보기'로 들어오면 후기 상세 창을 바로 연다
  const location = useLocation()
  const openReviewOnLoad = (location.state as { openReview?: boolean } | null)?.openReview === true
  useEffect(() => {
    api.getInspection(Number(id)).then((r) => {
      setResult(r)
      if (openReviewOnLoad && r.wearReview) setReviewOpen(true)
    }).catch(setError)
  }, [id, openReviewOnLoad])

  if (error) return <div className="page-pad"><ErrorNotice error={error} /></div>
  if (!result) return <p className="muted page-pad">불러오는 중…</p>

  const { summary, items, product } = result
  // 섹션은 응답의 items 순서(주의 → 안심 → 확인 불가)대로 나눠 그린다 (wireframe-v2-notes 4장)
  const sections: { verdict: Verdict; title: string; list: ResultItem[] }[] = [
    { verdict: 'CAUTION', title: '주의 항목', list: items.filter((i) => i.verdict === 'CAUTION') },
    { verdict: 'SAFE', title: '안심 항목', list: items.filter((i) => i.verdict === 'SAFE') },
    { verdict: 'UNKNOWN', title: '확인 불가 항목', list: items.filter((i) => i.verdict === 'UNKNOWN') },
  ]
  // 처음에는 첫 번째 주의 카드만 펼친다. 펼칠 내용(근거·안내 문구)이 없는 카드는 건너뛴다
  const firstCaution = items.find((i) => i.verdict === 'CAUTION' && (i.evidences.length > 0 || !!i.note))?.code
  // 캡처 검사는 쇼핑몰·리뷰 수가 null이라 해당 줄을 숨긴다
  const shopName = product.shopName ?? null
  const shared = result.sharedReviews
  return (
    <div className="result-page">
      <div className="topbar">
        {/* 와이어처럼 뒤로 가기 없이 제목만. 아래 북마크·링크 버튼으로 나간다 (1차 디자인 합의와 같음) */}
        상품 결과지
        {/* 오른쪽 위 ⋯ 메뉴: 기록 삭제 (api.md 1-5 DELETE) */}
        <div className="result-top" ref={menuRef}>
          <button type="button" className="more-btn" aria-label="더보기" aria-haspopup="menu" aria-expanded={menuOpen} onClick={() => setMenuOpen((v) => !v)}>⋯</button>
          {menuOpen && (
            <div className="more-menu" role="menu">
              <button type="button" role="menuitem" className="danger" onClick={() => { setMenuOpen(false); setConfirmDelete(true) }}>기록 삭제</button>
            </div>
          )}
        </div>
      </div>

      <div className="result-product">
        {product.imageUrl ? <img className="result-thumb" src={product.imageUrl} alt="" /> : <span className="result-thumb" />}
        <div className="result-info">
          <h1 className="result-name">{displayProductName(product.name)}</h1>
          {/* 와이어는 쇼핑몰 로고 원 + 이름. 로고 파일이 없어 이름만 쓴다 (1차 디자인 합의: 기본은 글자) */}
          {shopName && <p className="result-shop">{SHOP_LABEL[shopName] ?? shopName}</p>}
          {/* 구매 단계가 없어 '착용 후기 남김'만 쓴다 (wireframe-v2-notes 4장). 후기 내용은 '후기 보기'로 상세 창에서 본다 */}
          {result.wearReview && (
            <p className="result-status">
              착용 후기 남김
              <button type="button" className="link-btn" onClick={() => setReviewOpen(true)}>후기 보기 ›</button>
            </p>
          )}
        </div>
      </div>

      {/* 캡처 검사는 sharedReviews가 null이라 '타인 후기' 탭을 숨긴다 */}
      {shared && (
        <div className="tabs result-tabs" role="tablist">
          <button type="button" role="tab" aria-selected={tab === 'RESULT'} className={tab === 'RESULT' ? 'on' : ''} onClick={() => setTab('RESULT')}>검사 결과</button>
          <button type="button" role="tab" aria-selected={tab === 'OTHERS'} className={tab === 'OTHERS' ? 'on' : ''} onClick={() => setTab('OTHERS')}>
            타인 후기 {shared.totalCount}
          </button>
        </div>
      )}

      {shared && tab === 'OTHERS' ? (
        <OtherReviewsTab shop={shared.shop} productId={shared.productId} />
      ) : (
        <div className="page-pad result-body">
          {/* 와이어: 화살표로 이어진 한 줄 (주의 ▶ 안심 ▶ 확인 불가) */}
          <div className={`result-summary${summary.unknownCount > 0 ? ' three' : ''}`}>
            <span className="caution">주의 항목 {summary.cautionCount}개</span>
            <span className="safe">안심 항목 {summary.safeCount}개</span>
            {summary.unknownCount > 0 && <span className="unknown">확인 불가 {summary.unknownCount}개</span>}
          </div>
          {summary.basis === 'DEFAULT' && (
            <p className="result-basis">프로필이 비어 있어 6개 감각 축 기준으로 판정했어요.</p>
          )}

          {/* 와이어에는 없지만 감각 점수 칸은 그대로 둔다 (wireframe-v2-notes 4장 '게이지와 점수') */}
          <section className="score-block">
            <h2 className="result-h2">감각 점수</h2>
            <AxisGauge scores={result.axisScores} highlightAxes={result.highlightAxes} />
            <p className="score-note">
              점수는 소재와 리뷰를 모두 반영해요. 주의는 실제 불편을 말한 리뷰나 구조 정보가 있을 때 떠요.
            </p>
          </section>

          {sections.filter((s) => s.list.length > 0).map((s) => (
            <section key={s.verdict} className="item-section">
              <h2 className={`section-chip ${s.verdict.toLowerCase()}`}>{s.title}</h2>
              {s.list.map((item) => (
                <ItemCard key={item.code} item={item} defaultOpen={item.code === firstCaution} reviewCount={summary.reviewCount} />
              ))}
            </section>
          ))}

          <FabricLibrary materials={product.materials} />
        </div>
      )}

      {/* 북마크 = 기존 '저장'(검사 내역으로 가기). 결과는 이미 저장돼 있어 API를 부르지 않는다 (wireframe-v2-notes 4장) */}
      <div className="result-bottom">
        <button type="button" className="bookmark-btn" aria-label="검사 내역으로 가기" onClick={() => navigate('/history')}>
          <BookmarkIcon />
        </button>
        {product.url ? (
          <a className="btn" href={product.url} target="_blank" rel="noopener noreferrer">제품 링크로 바로가기</a>
        ) : (
          <button type="button" className="btn" onClick={() => navigate('/history')}>검사 내역으로 가기</button>
        )}
      </div>

      {confirmDelete && (
        <DeleteConfirm
          inspectionId={result.inspectionId}
          purchased={result.purchased}
          onCancel={closeDelete}
          // 지운 뒤에는 검사 기록 목록으로 돌아가 다시 불러오고 짧게 알린다
          onDeleted={() => navigate('/history', { replace: true, state: { toast: '기록을 삭제했어요' } })}
        />
      )}
      {reviewOpen && result.wearReview && (
        <WearReviewSheet
          inspectionId={result.inspectionId}
          review={result.wearReview}
          productName={product.name}
          imageUrl={product.imageUrl}
          onClose={closeReview}
          onSharedChange={(shared) => setResult((prev) => (prev?.wearReview ? { ...prev, wearReview: { ...prev.wearReview, shared } } : prev))}
        />
      )}
    </div>
  )
}

// 리뷰가 4개 이상이면 3개만 보이고 나머지는 '리뷰 n개 더 보기'로 펼친다
const REVIEW_PREVIEW = 3

// 항목 카드: 제목 줄을 누르면 근거를 펼친다. 근거는 리뷰 / 상품정보로 나눠 보여 준다
function ItemCard({ item, defaultOpen, reviewCount }: { item: ResultItem; defaultOpen: boolean; reviewCount: number | null }) {
  // 펼쳐도 보여 줄 근거·안내 문구가 없으면 '자세히보기'를 숨기고 접힌 채로 둔다 (wireframe-v2-notes, docs #90)
  const hasBody = item.evidences.length > 0 || !!item.note
  const [open, setOpen] = useState(defaultOpen && hasBody)
  const [allReviews, setAllReviews] = useState(false)
  const reviews = item.evidences.filter((e) => e.source === 'REVIEW')
  const productInfo = item.evidences.filter((e) => e.source === 'PRODUCT')
  const shownReviews = allReviews || reviews.length <= REVIEW_PREVIEW ? reviews : reviews.slice(0, REVIEW_PREVIEW)
  const verdict = item.verdict.toLowerCase()
  return (
    <div className={`item-card ${verdict}${open ? ' open' : ''}${hasBody ? '' : ' no-body'}`}>
      <div className="item-head" onClick={hasBody ? () => setOpen((v) => !v) : undefined}>
        <b className="item-title">{item.label}</b>
        {/* 프로필에 없지만 내 기준 축 점수가 높아 더해진 주의 (api.md 1-4). 와이어의 게이지 자리(제목 줄 오른쪽)에 둔다 */}
        {item.relatedAxis && <span className="related-axis">내 기준 '{AXIS_LABEL[item.relatedAxis]}'{withParticle(AXIS_LABEL[item.relatedAxis])} 관련</span>}
      </div>
      {open && (
        <div className="item-body">
          {/* 주의 카드에만. 캡처 검사(reviewCount null)이거나 리뷰 근거가 없으면 숨긴다 (api.md 1-4 FE 참고) */}
          {item.verdict === 'CAUTION' && reviewCount != null && reviews.length > 0 && (
            <p className="item-mention">분석한 리뷰 {reviewCount}개에서 {reviews.length}번 언급됐어요</p>
          )}
          {shownReviews.map((ev, i) => (
            <p key={`r${i}`} className="ev-row"><span className="ev-src">리뷰</span><span>{ev.text}</span></p>
          ))}
          {reviews.length > REVIEW_PREVIEW && !allReviews && (
            <button type="button" className="ev-more" onClick={() => setAllReviews(true)}>
              리뷰 {reviews.length - REVIEW_PREVIEW}개 더 보기
            </button>
          )}
          {productInfo.map((ev, i) => (
            <p key={`p${i}`} className="ev-row"><span className="ev-src">상품정보</span><span>{ev.text}</span></p>
          ))}
          {/* 근거가 없으면 note(찾지 못함·확인 불가 이유)를 그대로 보여 준다 */}
          {item.evidences.length === 0 && item.note && <p className="ev-row ev-note">{item.note}</p>}
        </div>
      )}
      {/* 와이어: 접혀 있으면 가운데 "자세히보기" + ⌄, 펼치면 근거 아래 ⌃만 */}
      {hasBody && (
        <button type="button" className="item-toggle" aria-expanded={open} aria-label={open ? `${item.label} 접기` : `${item.label} 자세히보기`} onClick={() => setOpen((v) => !v)}>
          {!open && <span>자세히보기</span>}
          <ItemChevron up={open} />
        </button>
      )}
    </div>
  )
}

// 과/와: 마지막 한글 글자의 받침으로 고른다 ('열감(통기)'처럼 괄호가 붙어도 '기'를 본다)
function withParticle(word: string): string {
  const hangul = [...word].reverse().find((ch) => ch >= '가' && ch <= '힣')
  if (!hangul) return '과(와)'
  return (hangul.charCodeAt(0) - 0xac00) % 28 === 0 ? '와' : '과'
}
