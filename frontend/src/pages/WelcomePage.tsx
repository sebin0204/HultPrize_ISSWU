import { Link } from 'react-router-dom'

// 첫 화면 (F-24). 로그인하지 않았고 온보딩도 하지 않은 첫 방문에만 보인다 (HomePage가 보냄).
// 앱 이름 '안다 (Anda)' (docs/wireframe-v2-notes.md 1장)
// 가입하면 온보딩으로, 로그인하면 계정의 프로필이 있으므로 바로 홈으로 간다.
export default function WelcomePage() {
  return (
    <div className="welcome">
      <h1 className="welcome-name">안다</h1>
      <div className="welcome-actions">
        <Link to="/login" className="btn welcome-login">로그인</Link>
        <Link to="/signup" className="btn welcome-signup">회원가입</Link>
      </div>
    </div>
  )
}
