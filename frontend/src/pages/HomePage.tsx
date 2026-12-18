import { useEffect, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import { HomeImageArt, HomeLinkArt } from '../components/icons'
import { isOnboarded } from '../onboarding'

// 홈 = 2차 와이어 '홈 시안 3' 그대로 (인사 + 카드 두 장). 검사 기록은 하단 메뉴 '검사 내역'에서 본다
export default function HomePage() {
  const [nickname, setNickname] = useState<string | null>(null)

  useEffect(() => {
    // 로그인했으면 닉네임을 가져온다 (api.md 1-8 GET /api/me). 게스트는 닉네임 없이 인사한다
    if (getToken()) api.getMe().then((me) => setNickname(me.nickname)).catch(() => setNickname(null))
  }, [])

  // 처음 오는 사람은 온보딩부터
  // 첫 방문(로그인 전)은 로그인·회원가입이 있는 첫 화면으로, 방금 가입해 온보딩 전이면 온보딩으로 보낸다
  if (!isOnboarded()) return <Navigate to={getToken() ? '/onboarding' : '/welcome'} replace />

  return (
    <div>
      <header className="home-head">
        <h1>안녕하세요{nickname ? ` ${nickname}님` : ''}<br />편안한지 확인하고 싶은 옷이 있나요?</h1>
      </header>

      <div className="home-body">
        <Link to="/inspect/link" className="home-card link">
          <strong>상품 링크로<br />옷 확인하기</strong>
          <small>외부 쇼핑몰의<br />링크를 첨부</small>
          <HomeLinkArt />
        </Link>
        <Link to="/inspect/capture" className="home-card capture">
          <strong>캡쳐 사진으로<br />옷 확인하기</strong>
          <small>갤러리 사진을<br />바로 첨부</small>
          <HomeImageArt />
        </Link>
      </div>
    </div>
  )
}
