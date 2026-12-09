import { useState } from 'react'
import ProfileEditor from '../components/ProfileEditor'

// F-04 마이페이지: 프로필 수정
export default function MyPage() {
  const [saved, setSaved] = useState(false)
  return (
    <div className="page-pad" style={{ paddingBottom: 40 }}>
      <h1 className="h1">마이페이지</h1>
      <ProfileEditor submitLabel="저장" onDone={() => setSaved(true)} />
      {saved && <p className="muted">저장했어요.</p>}
    </div>
  )
}
