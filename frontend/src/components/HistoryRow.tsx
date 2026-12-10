import { useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { HistoryItem } from '../api/types'
import { displayProductName } from '../productName'

// 홈의 '내 라이브러리'와 검사 기록 화면이 같이 쓰는 한 줄.
// 오른쪽 버튼은 상태에 따라 바뀐다 (F-16 구매 표시 → F-17 착용 후기):
//   구매 표시 전 '구매했어요' → 누르면 구매 표시(api.md 1-6) 후 '후기 쓰기' → 후기를 쓰면 버튼 없음
export default function HistoryRow({ item, onPurchased }: { item: HistoryItem; onPurchased?: (id: number) => void }) {
  const [purchased, setPurchased] = useState(item.purchased)
  const [sending, setSending] = useState(false)
  const [failed, setFailed] = useState(false)

  const markPurchased = async () => {
    setSending(true)
    setFailed(false)
    try {
      await api.markPurchased(item.inspectionId)
      setPurchased(true)
      onPurchased?.(item.inspectionId)
    } catch {
      setFailed(true)
    } finally {
      setSending(false)
    }
  }

  return (
    <div className="hist-item">
      {item.imageUrl ? <img className="hist-thumb" src={item.imageUrl} alt="" /> : <div className="hist-thumb" />}
      <Link className="hist-main" to={`/result/${item.inspectionId}`}>
        <b>{displayProductName(item.productName)}</b>
        <span className="hist-badges">
          <span className="badge caution">주의 {item.cautionCount}</span>
          <span className="badge safe">안심 {item.safeCount}</span>
        </span>
        {failed && <span className="hist-error">구매 표시를 못 했어요. 다시 눌러 주세요.</span>}
      </Link>
      {!purchased && (
        <button type="button" className="btn small ghost-outline" disabled={sending} onClick={() => void markPurchased()}>
          구매했어요
        </button>
      )}
      {purchased && !item.wearReviewed && (
        <Link className="btn small" to={`/review/${item.inspectionId}`} style={{ display: 'inline-flex', alignItems: 'center', textDecoration: 'none' }}>
          후기 쓰기
        </Link>
      )}
    </div>
  )
}
