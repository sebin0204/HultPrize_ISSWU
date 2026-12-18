import { Link } from 'react-router-dom'
import type { HistoryItem } from '../api/types'
import { displayProductName } from '../productName'

// 홈의 '최근 검사'와 검사 내역 화면이 같이 쓰는 한 줄 (2차 와이어 '검사 기록').
// '구매했어요' 단계는 없다. 후기가 없는 기록에 바로 '후기 쓰기'를 보여 주고,
// 후기를 남기면 서버가 자동으로 구매 완료로 바꾼다 (wireframe-v2-notes 5장, api.md 1-6·1-7)
export default function HistoryRow({ item }: { item: HistoryItem }) {
  return (
    <div className="hist-item">
      {item.imageUrl ? <img className="hist-thumb" src={item.imageUrl} alt="" /> : <div className="hist-thumb" />}
      <Link className="hist-main" to={`/result/${item.inspectionId}`}>
        <b>{displayProductName(item.productName)}</b>
        <span className="hist-badges">
          <span className="badge caution">주의 {item.cautionCount}</span>
          <span className="badge safe">안심 {item.safeCount}</span>
          {item.unknownCount > 0 && <span className="badge unknown">확인 불가 {item.unknownCount}</span>}
        </span>
      </Link>
      {!item.wearReviewed && (
        <Link className="btn small hist-review-btn" to={`/review/${item.inspectionId}`}>후기 쓰기</Link>
      )}
    </div>
  )
}
