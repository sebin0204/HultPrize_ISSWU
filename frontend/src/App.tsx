import { useEffect } from 'react'
import { Navigate, Route, Routes, useNavigate } from 'react-router-dom'
import { setUnauthorizedHandler } from './api/client'
import Layout from './components/Layout'
import CaptureInspectPage from './pages/CaptureInspectPage'
import HistoryPage from './pages/HistoryPage'
import HomePage from './pages/HomePage'
import LinkInspectPage from './pages/LinkInspectPage'
import LoginPage from './pages/LoginPage'
import MyPage from './pages/MyPage'
import OnboardingPage from './pages/OnboardingPage'
import ProductReviewsPage from './pages/ProductReviewsPage'
import ResultPage from './pages/ResultPage'
import ReviewPage from './pages/ReviewPage'
import ReviewsPage from './pages/ReviewsPage'
import SignupPage from './pages/SignupPage'
import WearReviewsPage from './pages/WearReviewsPage'
import WelcomePage from './pages/WelcomePage'

// 화면 경로. 기능 ID는 frontend/AGENTS.md의 담당 기능 표 기준.
export default function App() {
  const navigate = useNavigate()
  // 토큰이 만료되면(일반 API의 401 UNAUTHORIZED) 로그인 화면으로 보낸다 (api.md 0-2)
  useEffect(() => {
    setUnauthorizedHandler(() => navigate('/login', { replace: true }))
  }, [navigate])

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<HomePage />} /> {/* 홈 시안 1 + 내 라이브러리 */}
        <Route path="/welcome" element={<WelcomePage />} /> {/* F-24 첫 화면: 로그인·회원가입 */}
        <Route path="/onboarding" element={<OnboardingPage />} /> {/* F-01~F-03 */}
        <Route path="/inspect/link" element={<LinkInspectPage />} /> {/* F-06 */}
        <Route path="/inspect/capture" element={<CaptureInspectPage />} /> {/* F-05 */}
        <Route path="/result/:id" element={<ResultPage />} /> {/* F-08, F-09, F-13, F-14 */}
        <Route path="/history" element={<HistoryPage />} /> {/* F-15 */}
        <Route path="/review/:id" element={<ReviewPage />} /> {/* F-17 */}
        <Route path="/reviews" element={<ReviewsPage />} /> {/* F-26, F-28 후기 탭 */}
        <Route path="/reviews/product/:shop/:productId" element={<ProductReviewsPage />} /> {/* F-27 옷별 후기 */}
        <Route path="/mypage" element={<MyPage />} /> {/* F-04 */}
        <Route path="/mypage/wear-reviews" element={<WearReviewsPage />} /> {/* F-17 내 착용 기록 */}
        <Route path="/login" element={<LoginPage />} /> {/* F-24 */}
        <Route path="/signup" element={<SignupPage />} /> {/* F-24 */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
