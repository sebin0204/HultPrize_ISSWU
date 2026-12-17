import { NavLink, Outlet, useLocation } from 'react-router-dom'

// 첫 화면·온보딩·검사 진행·후기 쓰기·로그인·가입은 화면 전체를 쓰므로 하단 탭을 숨긴다
const FULL_SCREEN_PREFIXES = ['/welcome', '/onboarding', '/inspect', '/review', '/login', '/signup']

export default function Layout() {
  const { pathname } = useLocation()
  // '/review'(후기 쓰기)와 '/reviews'(후기 탭)를 구분하려고 경로 조각 단위로 비교한다
  const showNav = !FULL_SCREEN_PREFIXES.some((p) => pathname === p || pathname.startsWith(`${p}/`))
  return (
    <div className="app">
      <main className="page">
        <Outlet />
      </main>
      {showNav && (
        <nav className="nav">
          <NavLink to="/" end>홈</NavLink>
          <NavLink to="/history">기록</NavLink>
          <NavLink to="/reviews">후기</NavLink>
          <NavLink to="/mypage">마이</NavLink>
        </nav>
      )}
    </div>
  )
}
