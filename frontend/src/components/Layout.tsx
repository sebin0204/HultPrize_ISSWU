import { NavLink, Outlet } from 'react-router-dom'

export default function Layout() {
  return (
    <div className="app">
      <main className="page">
        <Outlet />
      </main>
      <nav className="nav">
        <NavLink to="/inspect">검사</NavLink>
        <NavLink to="/history">기록</NavLink>
        <NavLink to="/mypage">마이</NavLink>
      </nav>
    </div>
  )
}
