import { useCallback, useEffect, useMemo, useState } from 'react'
import { useLocation } from 'react-router-dom'
import { api } from '../api'
import type { HistoryItem } from '../api/types'
import DeleteConfirm from '../components/DeleteConfirm'
import ErrorNotice from '../components/ErrorNotice'
import HistoryRow from '../components/HistoryRow'
import SwipeRow from '../components/SwipeRow'

type Tab = 'ALL' | 'PURCHASED'

// F-15 검사 내역 (2차 와이어 '검사 기록'): 탭(모든 기록 / 구매 완료), 총 개수, 정렬, 후기 쓰기 버튼,
// 한 줄을 왼쪽으로 밀면 '삭제' (api.md 1-5 DELETE)
export default function HistoryPage() {
  const [items, setItems] = useState<HistoryItem[] | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [tab, setTab] = useState<Tab>('ALL')
  const [newestFirst, setNewestFirst] = useState(true)
  // 밀어서 '삭제'가 드러난 줄은 하나만 둔다
  const [openId, setOpenId] = useState<number | null>(null)
  const [confirm, setConfirm] = useState<HistoryItem | null>(null)

  const load = useCallback(() => {
    api.listInspections().then((r) => setItems(r.inspections)).catch(setError)
  }, [])
  useEffect(load, [load])

  // 후기 저장 후 넘어오면 '기록했어요' 같은 짧은 안내를 잠깐 띄운다 (ReviewPage가 state로 넘김)
  const location = useLocation()
  const [toast, setToast] = useState<string | null>((location.state as { toast?: string } | null)?.toast ?? null)
  useEffect(() => {
    if (!toast) return
    const timer = setTimeout(() => setToast(null), 2000)
    return () => clearTimeout(timer)
  }, [toast])

  const shown = useMemo(() => {
    const list = (items ?? []).filter((i) => tab === 'ALL' || i.purchased)
    return [...list].sort((a, b) =>
      newestFirst ? b.createdAt.localeCompare(a.createdAt) : a.createdAt.localeCompare(b.createdAt),
    )
  }, [items, tab, newestFirst])

  return (
    <div className="history-page">
      <div className="topbar">검사 내역</div>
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
              {newestFirst ? '최근 검사한 순' : '오래된 순'}
              {/* 와이어의 꺾쇠 (10x4.6, #777) */}
              <svg width="12" height="6" viewBox="355.5 166.5 12 6" fill="none" aria-hidden><path d="M356.5 167.5L360.793 171.793C361.183 172.183 361.817 172.183 362.207 171.793L366.5 167.5" stroke="#777" strokeLinecap="round" /></svg>
            </button>
          </div>
          {shown.length === 0 && (
            <p className="muted page-pad">{tab === 'ALL' ? '아직 검사한 상품이 없어요.' : '후기를 남긴 상품이 여기에 모여요.'}</p>
          )}
          {shown.map((item) => (
            <SwipeRow
              key={item.inspectionId}
              open={openId === item.inspectionId}
              onOpenChange={(open) => setOpenId(open ? item.inspectionId : null)}
              onDelete={() => setConfirm(item)}
            >
              <HistoryRow item={item} />
            </SwipeRow>
          ))}
        </>
      )}
      {confirm && (
        <DeleteConfirm
          inspectionId={confirm.inspectionId}
          purchased={confirm.purchased}
          onCancel={() => setConfirm(null)}
          // 지운 뒤 목록을 다시 불러오고 짧게 알린다
          onDeleted={() => {
            setConfirm(null)
            setOpenId(null)
            load()
            setToast('기록을 삭제했어요')
          }}
        />
      )}
      {toast && <div className="toast" role="status">{toast}</div>}
    </div>
  )
}
