import { useEffect, useState } from 'react'
import { useParams } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult } from '../api/types'
import AxisRadar from '../components/AxisRadar'
import ErrorNotice from '../components/ErrorNotice'
import FabricLibrary from '../components/FabricLibrary'
import { AXIS_LABEL, VERDICT_LABEL } from '../constants/codes'
import { displayProductName } from '../productName'

// F-08, F-09 요약과 근거 카드, F-13 육각형 차트. 화면 구성은 와이어프레임 이후에 다듬는다.
export default function ResultPage() {
  const { id } = useParams()
  const [result, setResult] = useState<InspectionResult | null>(null)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.getInspection(Number(id)).then(setResult).catch(setError)
  }, [id])

  if (error) return <div className="page-pad"><ErrorNotice error={error} /></div>
  if (!result) return <p className="muted page-pad">불러오는 중…</p>

  const { summary, items, product } = result
  return (
    <div className="page-pad">
      <h1 className="h1">{displayProductName(product.name)}</h1>
      <p>
        <b>안심 {summary.safeCount}개</b> / <b>주의 {summary.cautionCount}개</b>
      </p>
      {summary.basis === 'DEFAULT' && (
        <p className="muted">프로필이 비어 있어 6개 감각 축 기준으로 판정했어요.</p>
      )}

      {items.map((item) => (
        <div key={item.code} className={`card ${item.verdict === 'CAUTION' ? 'caution' : ''}`}>
          <span className={`badge ${item.verdict === 'CAUTION' ? 'caution' : 'safe'}`}>
            {VERDICT_LABEL[item.verdict]}
          </span>
          <b>{item.label}</b>
          {item.evidences.map((ev, i) => (
            <p key={i} className="muted">
              {ev.source === 'PRODUCT' ? '상품 정보' : '후기'}: {ev.text}
            </p>
          ))}
        </div>
      ))}

      <h2 className="h2">감각 육각형</h2>
      <AxisRadar scores={result.axisScores} />
      {result.highlightAxes.length > 0 && (
        <p className="muted">
          내 프로필과 관련된 축: {result.highlightAxes.map((a) => AXIS_LABEL[a]).join(', ')}
        </p>
      )}

      <FabricLibrary materials={product.materials} />
    </div>
  )
}
