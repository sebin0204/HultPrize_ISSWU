import { Link } from 'react-router-dom'
import type { HistoryItem } from '../api/types'
import { displayProductName } from '../productName'

// 홈의 '내 라이브러리'와 검사 기록 화면이 같이 쓰는 한 줄.
// 후기 쓰기 버튼은 구매 표시를 했고 아직 후기를 안 쓴 상품에만 보인다.
export default function HistoryRow({ item }: { item: HistoryItem }) {
  const canReview = item.purchased && !item.wearReviewed
  return (
    <div className="hist-item">
      {item.imageUrl ? <img className="hist-thumb" src={item.imageUrl} alt="" /> : <div className="hist-thumb" />}
      <Link className="hist-main" to={`/result/${item.inspectionId}`}>
        <b>{displayProductName(item.productName)}</b>
        <span className="hist-badges">
          <span className="badge caution">주의 {item.cautionCount}</span>
          <span className="badge safe">안심 {item.safeCount}</span>
        </span>
      </Link>
      {canReview && (
        <Link className="btn small" to={`/review/${item.inspectionId}`} style={{ display: 'inline-flex', alignItems: 'center', textDecoration: 'none' }}>
          후기 쓰기
        </Link>
      )}
    </div>
  )
}
