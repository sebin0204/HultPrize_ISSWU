import { useEffect, useMemo, useState } from 'react'
import { api } from '../api'
import type { HistoryItem } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import HistoryRow from '../components/HistoryRow'

type Tab = 'ALL' | 'PURCHASED'

// F-15 검사 기록 (와이어프레임 '검사 기록'): 탭(모든 기록 / 구매 완료), 총 개수, 정렬, 후기 쓰기 버튼
export default function HistoryPage() {
  const [items, setItems] = useState<HistoryItem[] | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [tab, setTab] = useState<Tab>('ALL')
  const [newestFirst, setNewestFirst] = useState(true)

  useEffect(() => {
    api.listInspections().then((r) => setItems(r.inspections)).catch(setError)
  }, [])

  const shown = useMemo(() => {
    const list = (items ?? []).filter((i) => tab === 'ALL' || i.purchased)
    return [...list].sort((a, b) =>
      newestFirst ? b.createdAt.localeCompare(a.createdAt) : a.createdAt.localeCompare(b.createdAt),
    )
  }, [items, tab, newestFirst])

  return (
    <div>
      <div className="topbar">검사 기록</div>
      <div className="tabs">
        <button type="button" className={tab === 'ALL' ? 'on' : ''} onClick={() => setTab('ALL')}>모든 기록</button>
        <button type="button" className={tab === 'PURCHASED' ? 'on' : ''} onClick={() => setTab('PURCHASED')}>구매 완료</button>
      </div>
      {error ? (
        <div className="page-pad"><ErrorNotice error={error} /></div>
      ) : !items ? (
        <p className="muted page-pad">불러오는 중…</p>
      ) : (
        <>
          <div className="list-head">
            <span>총 {shown.length}개</span>
            <button type="button" onClick={() => setNewestFirst((v) => !v)}>
              {newestFirst ? '최근 검사한 순' : '오래된 순'} ⌄
            </button>
          </div>
          {shown.length === 0 && (
            <p className="muted page-pad">{tab === 'ALL' ? '아직 검사한 상품이 없어요.' : '구매 완료로 표시한 상품이 없어요.'}</p>
          )}
          {shown.map((item) => <HistoryRow key={item.inspectionId} item={item} />)}
        </>
      )}
    </div>
  )
}
