import { useEffect, useRef, useState } from 'react'
import { api } from '../api'
import { ApiError } from '../api/client'

// 검사 기록 삭제 확인 창 (api.md 1-5 DELETE). 검사 기록 목록과 결과지 ⋯ 메뉴에서 같이 쓴다.
// 삭제는 되돌릴 수 없어서 한 번 더 묻고, 구매 완료한 옷이면 착용 후기도 지워진다고 알린다
interface Props {
  inspectionId: number
  purchased: boolean
  onDeleted: () => void
  onCancel: () => void
}

export default function DeleteConfirm({ inspectionId, purchased, onDeleted, onCancel }: Props) {
  const [deleting, setDeleting] = useState(false)
  const [failed, setFailed] = useState(false)
  const cancelRef = useRef<HTMLButtonElement>(null)

  // 실수로 지우지 않게 처음 초점은 '취소'에 두고, Esc로 닫는다
  useEffect(() => {
    cancelRef.current?.focus()
    const onKey = (e: KeyboardEvent) => { if (e.key === 'Escape' && !deleting) onCancel() }
    window.addEventListener('keydown', onKey)
    return () => window.removeEventListener('keydown', onKey)
  }, [onCancel, deleting])

  const remove = async () => {
    setDeleting(true)
    setFailed(false)
    try {
      await api.deleteInspection(inspectionId)
      onDeleted()
    } catch (e) {
      // 404면 이미 없는 기록이라 지운 것과 같다 (다른 기기에서 먼저 지운 경우 등)
      if (e instanceof ApiError && e.status === 404) onDeleted()
      else {
        setFailed(true)
        setDeleting(false)
      }
    }
  }

  return (
    <div className="dialog-backdrop" onClick={() => !deleting && onCancel()}>
      <div className="dialog" role="alertdialog" aria-modal="true" aria-labelledby="delete-title" aria-describedby="delete-desc" onClick={(e) => e.stopPropagation()}>
        <h2 id="delete-title" className="h2">이 기록을 삭제할까요?</h2>
        <div id="delete-desc">
          <p>삭제하면 되돌릴 수 없어요.</p>
          {purchased && <p>구매 완료한 옷이에요. 남긴 착용 후기도 함께 삭제돼요.</p>}
        </div>
        {failed && <p className="error" role="alert">삭제하지 못했어요. 다시 시도해 주세요.</p>}
        <div className="dialog-actions">
          <button ref={cancelRef} type="button" className="btn outline" disabled={deleting} onClick={onCancel}>취소</button>
          <button type="button" className="btn danger" disabled={deleting} onClick={() => void remove()}>
            {deleting ? '삭제하는 중…' : '삭제'}
          </button>
        </div>
      </div>
    </div>
  )
}
