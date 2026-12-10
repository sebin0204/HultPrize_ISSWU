import { useEffect, useState } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import type { HistoryItem } from '../api/types'
import HistoryRow from '../components/HistoryRow'
import { ImageIcon, LinkIcon, SearchIcon } from '../components/icons'
import { isOnboarded } from '../onboarding'

// 홈 = 와이어프레임 '홈 시안 1'(카드 두 장) + 아래 '내 라이브러리'(최근 검사 기록)
export default function HomePage() {
  const navigate = useNavigate()
  const [recent, setRecent] = useState<HistoryItem[] | null>(null)
  const [nickname, setNickname] = useState<string | null>(null)

  useEffect(() => {
    api.listInspections().then((r) => setRecent(r.inspections.slice(0, 3))).catch(() => setRecent([]))
    // 로그인했으면 닉네임을 가져온다 (api.md 1-8 GET /api/me). 게스트는 닉네임 없이 인사한다
    if (getToken()) api.getMe().then((me) => setNickname(me.nickname)).catch(() => setNickname(null))
  }, [])

  // 처음 오는 사람은 온보딩부터
  // 첫 방문(로그인 전)은 로그인·회원가입이 있는 첫 화면으로, 방금 가입해 온보딩 전이면 온보딩으로 보낸다
  if (!isOnboarded()) return <Navigate to={getToken() ? '/onboarding' : '/welcome'} replace />

  return (
    <div>
      <header className="home-head">
        <h1>안녕하세요{nickname ? ` ${nickname}님` : ''}<br />자세히 보고 싶은 옷이 있으신가요?</h1>
        {/* 시안의 검색창: 링크 검사로 연결 (직접 검색 기능은 정해지지 않음) */}
        <button type="button" className="home-search" onClick={() => navigate('/inspect/link')}>
          소재 확인을 원하는 제품을 검색하세요
          <SearchIcon />
        </button>
      </header>

      <div className="home-body">
        <div className="home-cards">
          <Link to="/inspect/link" className="home-card link">
            <strong>상품 링크로<br />자세히 보기</strong>
            <span style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between' }}>
              <small>외부 쇼핑몰의<br />링크를 첨부</small>
              <LinkIcon color="#fff" />
            </span>
          </Link>
          <Link to="/inspect/capture" className="home-card capture">
            <strong>캡쳐 사진으로<br />자세히 보기</strong>
            <span style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between' }}>
              <small>갤러리 사진을<br />바로 첨부</small>
              <ImageIcon color="#fff" />
            </span>
          </Link>
        </div>

        <div className="section-head">
          <h2 className="h2">내 라이브러리</h2>
          <Link to="/history">전체 보기</Link>
        </div>
        {recent === null && <p className="muted">불러오는 중…</p>}
        {recent?.length === 0 && <p className="muted">아직 검사한 상품이 없어요. 위에서 첫 검사를 시작해 보세요.</p>}
      </div>
      <div>{recent?.map((item) => <HistoryRow key={item.inspectionId} item={item} />)}</div>
    </div>
  )
}
