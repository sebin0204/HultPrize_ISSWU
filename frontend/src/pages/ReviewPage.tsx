import { useNavigate } from 'react-router-dom'

// 후기 쓰기 화면은 와이어프레임(별점·사진·서술 4칸)과 API(느낌·부위·메모)가 달라 결정 후에 만든다.
export default function ReviewPage() {
  const navigate = useNavigate()
  return (
    <div>
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        후기 쓰기
      </div>
      <p className="muted page-pad">후기 쓰기 화면은 준비 중이에요.</p>
    </div>
  )
}
