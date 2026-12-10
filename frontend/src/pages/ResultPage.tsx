import { useEffect, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult } from '../api/types'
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

      {items.map((item) => (
        <div key={item.code} className={`card ${item.verdict === 'CAUTION' ? 'caution' : ''}`}>
          <span className={`badge ${item.verdict === 'CAUTION' ? 'caution' : 'safe'}`}>
            {VERDICT_LABEL[item.verdict]}
          </span>
          <b>{item.label}</b>
          {/* 근거 자리: 원문 근거가 있으면 그것을, 없고 note가 있으면 '찾지 못함' 안내를 보여 준다 */}
          {item.evidences.map((ev, i) => (
            <p key={i} className="muted">
              {ev.source === 'PRODUCT' ? '상품 정보' : '후기'}: {ev.text}
            </p>
          ))}
          {item.evidences.length === 0 && item.note && <p className="muted">{item.note}</p>}
        </div>
      ))}

      <h2 className="h2" style={{ marginTop: 24 }}>감각 6개 축</h2>
      <AxisGauge scores={result.axisScores} highlightAxes={result.highlightAxes} />

      <FabricLibrary materials={product.materials} />

      <div className="result-actions">
        <p className="muted" style={{ textAlign: 'center' }}>검사 결과는 기록에 자동으로 저장돼요.</p>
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
