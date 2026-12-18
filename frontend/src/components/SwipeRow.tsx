import { useRef, useState, type ReactNode } from 'react'

// 왼쪽으로 밀면 오른쪽에 '삭제' 버튼이 드러나는 한 줄 (검사 기록 목록).
// 마우스로 끌어도 되고, 키보드로 Tab을 눌러 '삭제'에 가면 줄이 열린다.
// 열려 있을 때 줄을 누르면 결과지로 가지 않고 닫기만 한다
const ACTION_WIDTH = 80
const OPEN_THRESHOLD = ACTION_WIDTH / 2
// 이만큼 움직이기 전에는 누르기로 본다
const DRAG_SLOP = 8

interface Props {
  open: boolean
  onOpenChange: (open: boolean) => void
  onDelete: () => void
  children: ReactNode
}

export default function SwipeRow({ open, onOpenChange, onDelete, children }: Props) {
  const start = useRef<{ x: number; y: number; base: number } | null>(null)
  const [dragX, setDragX] = useState<number | null>(null)
  // 끌었거나 가로 방향이 아니면 이번 손가락 움직임은 무시한다
  const mode = useRef<'idle' | 'drag' | 'scroll'>('idle')
  const suppressClick = useRef(false)

  const x = dragX ?? (open ? -ACTION_WIDTH : 0)

  const onPointerDown = (e: React.PointerEvent) => {
    if (e.button !== 0) return
    start.current = { x: e.clientX, y: e.clientY, base: open ? -ACTION_WIDTH : 0 }
    mode.current = 'idle'
  }

  const onPointerMove = (e: React.PointerEvent) => {
    const s = start.current
    if (!s || mode.current === 'scroll') return
    const dx = e.clientX - s.x
    const dy = e.clientY - s.y
    if (mode.current === 'idle') {
      if (Math.abs(dx) < DRAG_SLOP && Math.abs(dy) < DRAG_SLOP) return
      // 세로로 더 움직이면 목록 스크롤이라 끌지 않는다
      if (Math.abs(dy) > Math.abs(dx)) { mode.current = 'scroll'; return }
      mode.current = 'drag'
      e.currentTarget.setPointerCapture(e.pointerId)
    }
    setDragX(Math.max(-ACTION_WIDTH, Math.min(0, s.base + dx)))
  }

  const onPointerEnd = () => {
    if (mode.current === 'drag' && dragX !== null) {
      suppressClick.current = true
      onOpenChange(dragX < -OPEN_THRESHOLD)
    }
    start.current = null
    mode.current = 'idle'
    setDragX(null)
  }

  // 끈 직후의 클릭, 열린 줄을 누른 클릭은 결과지로 가지 않게 막는다
  const onClickCapture = (e: React.MouseEvent) => {
    if (suppressClick.current || open) {
      e.preventDefault()
      e.stopPropagation()
      if (!suppressClick.current) onOpenChange(false)
    }
    suppressClick.current = false
  }

  return (
    <div className="swipe-row">
      <div
        className="swipe-content"
        style={{ transform: `translateX(${x}px)`, transition: dragX === null ? 'transform 0.2s' : 'none' }}
        onPointerDown={onPointerDown}
        onPointerMove={onPointerMove}
        onPointerUp={onPointerEnd}
        onPointerCancel={onPointerEnd}
        onClickCapture={onClickCapture}
        // 링크·사진을 끌면 브라우저가 따로 끌어 옮기기를 시작하므로 막는다
        onDragStart={(e) => e.preventDefault()}
      >
        {children}
      </div>
      {/* 줄 뒤(오른쪽)에 깔려 있다가 밀면 드러난다. Tab 순서는 줄 다음 */}
      <button
        type="button"
        className="swipe-delete"
        // 닫혀 있을 때는 투명하게 둔다 (줄 가장자리에 빨간 선이 비치지 않게). 포커스를 받으면 줄이 열린다
        style={{ width: ACTION_WIDTH, opacity: x === 0 ? 0 : 1 }}
        onFocus={() => onOpenChange(true)}
        onClick={onDelete}
      >
        삭제
      </button>
    </div>
  )
}
