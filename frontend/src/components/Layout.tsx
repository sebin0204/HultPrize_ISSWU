import type { ReactNode } from 'react'
import { NavLink, Outlet, useLocation } from 'react-router-dom'
import { NavHistoryIcon, NavHomeIcon, NavMyIcon, NavReviewIcon } from './icons'

// 첫 화면·온보딩·검사 진행·결과지·후기 쓰기·로그인·가입은 화면 전체를 쓰므로 하단 메뉴를 숨긴다 (결과지는 아래에 북마크·링크 버튼이 있음)
const FULL_SCREEN_PREFIXES = ['/welcome', '/onboarding', '/inspect', '/result', '/review', '/login', '/signup']

// 하단 메뉴 (2차 와이어, docs/wireframe-v2-notes.md 1장): 홈 / 후기 공유 / 검사 내역 / 마이페이지
const NAV: { to: string; label: string; end?: boolean; icon: (active: boolean) => ReactNode }[] = [
  { to: '/', label: '홈', end: true, icon: (a) => <NavHomeIcon active={a} /> },
  { to: '/reviews', label: '후기 공유', icon: (a) => <NavReviewIcon active={a} /> },
  { to: '/history', label: '검사 내역', icon: (a) => <NavHistoryIcon active={a} /> },
  { to: '/mypage', label: '마이페이지', icon: () => <NavMyIcon /> },
]

export default function Layout() {
  const { pathname } = useLocation()
  // '/review'(후기 쓰기)와 '/reviews'(후기 탭)를 구분하려고 경로 조각 단위로 비교한다
  const showNav = !FULL_SCREEN_PREFIXES.some((p) => pathname === p || pathname.startsWith(`${p}/`))
  return (
    <div className="app">
      <main className={`page${showNav ? ' with-nav' : ''}`}>
        <Outlet />
      </main>
      {showNav && (
        <nav className="nav" aria-label="메뉴">
          {NAV.map((n) => (
            <NavLink key={n.to} to={n.to} end={n.end}>
              {({ isActive }) => (
                <>
                  {n.icon(isActive)}
                  <span>{n.label}</span>
                </>
              )}
            </NavLink>
          ))}
        </nav>
      )}
    </div>
  )
}
