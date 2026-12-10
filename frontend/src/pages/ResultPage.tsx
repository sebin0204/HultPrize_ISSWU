import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult, ResultItem } from '../api/types'
import AxisGauge from '../components/AxisGauge'
import ErrorNotice from '../components/ErrorNotice'
import FabricLibrary from '../components/FabricLibrary'
import MaterialBar from '../components/MaterialBar'
import { VERDICT_LABEL } from '../constants/codes'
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

      <MaterialBar materials={product.materials} />

      {/* 화면 순서는 감각 점수 게이지 → 주의 항목 → 안심 항목 (디자인 합의 4번). 항목 카드에는 게이지 없이 근거만 보여 준다 */}
      <h2 className="h2" style={{ marginTop: 24 }}>감각 점수</h2>
      <AxisGauge scores={result.axisScores} highlightAxes={result.highlightAxes} />

      {cautions.length > 0 && <h2 className="h2" style={{ marginTop: 24 }}>주의 항목</h2>}
      {cautions.map((item) => <ItemCard key={item.code} item={item} />)}
      {safes.length > 0 && <h2 className="h2" style={{ marginTop: 24 }}>안심 항목</h2>}
      {safes.map((item) => <ItemCard key={item.code} item={item} />)}

      <FabricLibrary materials={product.materials} />

      <div className="result-actions">
        {product.url && (
          // F-16: 이 버튼이 구매 표시다. 새 탭은 기본 동작으로 바로 열고(팝업 차단 방지), 구매 표시는 함께 보낸다.
          // 구매 표시된 검사에만 기록 화면의 '후기 쓰기'가 나오므로, 실패해도 링크 이동은 막지 않고 다음 클릭에 다시 보낸다
          <a
            className="btn"
            style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', textDecoration: 'none' }}
            href={product.url}
            target="_blank"
            rel="noopener noreferrer"
            onClick={() => {
              if (result.purchased) return
              api.markPurchased(result.inspectionId)
                .then(() => setResult((r) => (r ? { ...r, purchased: true } : r)))
                .catch(() => {})
            }}
          >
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
      {item.evidences.map((ev, i) => (
        <p key={i} className="muted">
          {ev.source === 'PRODUCT' ? '상품 정보' : '후기'}: {ev.text}
        </p>
      ))}
      {item.evidences.length === 0 && item.note && <p className="muted">{item.note}</p>}
    </div>
  )
}
