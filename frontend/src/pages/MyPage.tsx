import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import type { AuthUser } from '../api/types'
import ProfileEditor from '../components/ProfileEditor'
import { endSession } from '../auth'

// F-04 마이페이지: 프로필 수정 + F-24 계정(로그인·가입·로그아웃)
export default function MyPage() {
  const navigate = useNavigate()
  const [saved, setSaved] = useState(false)
  const [me, setMe] = useState<AuthUser | null>(null)
  const loggedIn = getToken() !== null

  useEffect(() => {
    if (loggedIn) api.getMe().then(setMe).catch(() => setMe(null))
  }, [loggedIn])

  const logout = () => {
    endSession()
    navigate('/', { replace: true })
  }

  return (
    <div className="page-pad" style={{ paddingBottom: 40 }}>
      <h1 className="h1">마이페이지</h1>

      <section className="account">
        {loggedIn ? (
          <>
            <div>
              <b>{me ? `${me.nickname}님` : '불러오는 중…'}</b>
              {me && <span className="muted">{me.email}</span>}
            </div>
            <button type="button" className="btn small gray" onClick={logout}>로그아웃</button>
          </>
        ) : (
          <>
            <p className="muted" style={{ margin: 0 }}>로그인하면 다른 기기에서도 내 기준과 검사 기록을 볼 수 있어요.</p>
            <div className="account-actions">
              <Link to="/login" className="btn small">로그인</Link>
              <Link to="/signup" className="btn small ghost">회원가입</Link>
            </div>
          </>
        )}
      </section>

      <ProfileEditor submitLabel="저장" onDone={() => setSaved(true)} />
      {saved && <p className="muted">저장했어요.</p>}
    </div>
  )
}
