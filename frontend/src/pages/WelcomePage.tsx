import { useState } from 'react'
import { Link } from 'react-router-dom'
import PrivacyNotice from '../components/PrivacyNotice'

// 첫 화면 (F-24). 로그인하지 않았고 온보딩도 하지 않은 첫 방문에만 보인다 (HomePage가 보냄).
// 앱 이름 '안다 (Anda)' (docs/wireframe-v2-notes.md 1장)
// 가입하면 온보딩으로, 로그인하면 계정의 프로필이 있으므로 바로 홈으로 간다.
export default function WelcomePage() {
  const [showPrivacy, setShowPrivacy] = useState(false)
  return (
    <div className="welcome">
      <h1 className="welcome-name">안다</h1>
      <div className="welcome-actions">
        <Link to="/login" className="btn welcome-login">로그인</Link>
        <Link to="/signup" className="btn welcome-signup">회원가입</Link>
      </div>
      {/* 가입하지 않고 바로 써 보는 길. 회원가입보다 눈에 덜 띄게 작은 글자 링크로 둔다 */}
      <Link to="/onboarding" className="welcome-guest">로그인 없이 둘러보기</Link>
      <p className="welcome-privacy">
        둘러보기도 검사 기록이 저장돼요. <button type="button" onClick={() => setShowPrivacy(true)}>〉개인정보 안내</button>
      </p>
      {showPrivacy && <PrivacyNotice onClose={() => setShowPrivacy(false)} />}
    </div>
  )
}
