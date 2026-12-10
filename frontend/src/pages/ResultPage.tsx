import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult, ResultItem, WearReview } from '../api/types'
import AxisGauge from '../components/AxisGauge'
import ErrorNotice from '../components/ErrorNotice'
import FabricLibrary from '../components/FabricLibrary'
import MaterialBar from '../components/MaterialBar'
import { AXIS_LABEL, BODY_PART_LABEL, VERDICT_LABEL, WEAR_FEEDBACK_LABEL } from '../constants/codes'
import { displayProductName } from '../productName'

// F-08, F-09 요약과 근거 카드, F-13·F-14 6개 축 게이지, 맨 아래 원단 알아보기.
export default function ResultPage() {
  const { id } = useParams()
  const navigate = useNavigate()
  const [result, setResult] = useState<InspectionResult | null>(null)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.getInspection(Number(id)).then(setResult).catch(setError)
  }, [id])

  if (error) return <div className="page-pad"><ErrorNotice error={error} /></div>
  if (!result) return <p className="muted page-pad">불러오는 중…</p>

  const { summary, items, product } = result
  // 서버도 CAUTION을 먼저 주지만(api.md 1-4), 섹션을 나눠 그리므로 여기서 한 번 더 나눈다
  const cautions = items.filter((i) => i.verdict === 'CAUTION')
  const safes = items.filter((i) => i.verdict === 'SAFE')
  // 캡처 검사는 쇼핑몰·리뷰 수가 null이라 해당 줄을 숨긴다
  const meta = [product.shopName, summary.reviewCount != null ? `리뷰 ${summary.reviewCount}개를 분석했어요` : null].filter(Boolean)
  return (
    <div className="page-pad">
      <h1 className="h1">{displayProductName(product.name)}</h1>
      {meta.length > 0 && <p className="muted" style={{ marginTop: 6 }}>{meta.join(' · ')}</p>}
      <p>
        <b>안심 {summary.safeCount}개</b> / <b>주의 {summary.cautionCount}개</b>
      </p>
      {summary.basis === 'DEFAULT' && (
        <p className="muted">프로필이 비어 있어 6개 감각 축 기준으로 판정했어요.</p>
      )}

      {/* 착용 후기를 남겼으면 다시 볼 수 있게 요약 바로 아래에 보여 준다 (api.md 1-4 wearReview). 안 썼으면 null이라 숨김 */}
      {result.wearReview && <MyWearReview review={result.wearReview} />}

      <MaterialBar materials={product.materials} />

      {/* 화면 순서는 감각 점수 게이지 → 주의 항목 → 안심 항목 (디자인 합의 4번). 항목 카드에는 게이지 없이 근거만 보여 준다 */}
      <h2 className="h2" style={{ marginTop: 24 }}>감각 점수</h2>
      <AxisGauge scores={result.axisScores} highlightAxes={result.highlightAxes} />
      {/* 점수(소재+리뷰)와 항목별 주의(불편 리뷰·구조 정보)가 기준이 달라 생기는 오해를 막는 안내 */}
      <p className="muted" style={{ marginTop: 8 }}>
        점수는 소재와 리뷰를 모두 반영해요. 주의는 실제 불편을 말한 리뷰나 구조 정보가 있을 때 떠요.
      </p>

      {cautions.length > 0 && <h2 className="h2" style={{ marginTop: 24 }}>주의 항목</h2>}
      {cautions.map((item) => <ItemCard key={item.code} item={item} />)}
      {safes.length > 0 && <h2 className="h2" style={{ marginTop: 24 }}>안심 항목</h2>}
      {safes.map((item) => <ItemCard key={item.code} item={item} />)}

      <FabricLibrary materials={product.materials} />

      <div className="result-actions">
        {product.url && (
          <a className="btn" style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', textDecoration: 'none' }} href={product.url} target="_blank" rel="noopener noreferrer">
            저장 후 링크로 이동
          </a>
        )}
        <button type="button" className={product.url ? 'btn ghost' : 'btn'} onClick={() => navigate('/history')}>
          기록으로 가기
        </button>
      </div>
    </div>
  )
}

// 주의·안심 항목 카드. 원문 근거가 있으면 그것을, 없고 note가 있으면 '찾지 못함' 안내를 보여 준다
function ItemCard({ item }: { item: ResultItem }) {
  const caution = item.verdict === 'CAUTION'
  return (
    <div className={`card ${caution ? 'caution' : ''}`}>
      <span className={`badge ${caution ? 'caution' : 'safe'}`}>{VERDICT_LABEL[item.verdict]}</span>
      <b>{item.label}</b>
      {/* 프로필에 없지만 내 기준 축 점수가 높아 더해진 주의 (api.md 1-4 '내 기준 축 관련 주의') */}
      {item.relatedAxis && <p className="related-axis">내 기준 '{AXIS_LABEL[item.relatedAxis]}'{withParticle(AXIS_LABEL[item.relatedAxis])} 관련</p>}
      {item.evidences.map((ev, i) => (
        <p key={i} className="muted">
          {ev.source === 'PRODUCT' ? '상품 정보' : '후기'}: {ev.text}
        </p>
      ))}
      {item.evidences.length === 0 && item.note && <p className="muted">{item.note}</p>}
    </div>
  )
}

// 내가 남긴 착용 후기. 고른 느낌·부위·별점·메모를 그대로 보여 준다
function MyWearReview({ review }: { review: WearReview }) {
  const date = new Date(review.createdAt)
  const parts = review.bodyParts.filter((p) => p !== 'OTHER').map((p) => BODY_PART_LABEL[p])
  return (
    <section className="card my-review" aria-label="내 착용 후기">
      <div className="my-review-head">
        <h2 className="h2" style={{ margin: 0 }}>내 착용 후기</h2>
        {!Number.isNaN(date.getTime()) && <span className="caption">{date.getMonth() + 1}월 {date.getDate()}일</span>}
      </div>
      <div className="chips">
        {review.feedbacks.map((f) => <span key={f} className="chip on">{WEAR_FEEDBACK_LABEL[f]}</span>)}
      </div>
      {parts.length > 0 && <p className="muted">불편한 부위: {parts.join(', ')}</p>}
      {review.rating != null && (
        <p className="my-review-stars" aria-label={`별점 ${review.rating}점 (5점 만점)`}>
          {'★'.repeat(review.rating)}<span>{'★'.repeat(5 - review.rating)}</span>
        </p>
      )}
      {review.memo && <p className="my-review-memo">{review.memo}</p>}
    </section>
  )
}

// 과/와: 마지막 한글 글자의 받침으로 고른다 ('열감(통기)'처럼 괄호가 붙어도 '기'를 본다)
function withParticle(word: string): string {
  const hangul = [...word].reverse().find((ch) => ch >= '가' && ch <= '힣')
  if (!hangul) return '과(와)'
  return (hangul.charCodeAt(0) - 0xac00) % 28 === 0 ? '와' : '과'
}
