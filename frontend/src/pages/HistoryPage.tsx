import { useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { api } from '../api'
import type { HistoryItem } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'

// F-15 검사 기록 목록 (구매 표시·착용 후기는 F-16, F-17, F-19에서 이어서 구현)
export default function HistoryPage() {
  const [items, setItems] = useState<HistoryItem[] | null>(null)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    api.listInspections().then((r) => setItems(r.inspections)).catch(setError)
  }, [])

  if (error) return <ErrorNotice error={error} />
  if (!items) return <p className="muted">불러오는 중…</p>

  return (
    <div>
      <h1>검사 기록</h1>
      {items.length === 0 && <p className="muted">아직 검사한 상품이 없어요.</p>}
      {items.map((item) => (
        <Link key={item.inspectionId} to={`/result/${item.inspectionId}`} className="card" style={{ display: 'block', color: 'inherit', textDecoration: 'none' }}>
          <b>{item.productName}</b>
          <p className="muted">안심 {item.safeCount} · 주의 {item.cautionCount}</p>
        </Link>
      ))}
    </div>
  )
}
