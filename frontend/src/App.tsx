import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout'
import CaptureInspectPage from './pages/CaptureInspectPage'
import HistoryPage from './pages/HistoryPage'
import HomePage from './pages/HomePage'
import LinkInspectPage from './pages/LinkInspectPage'
import MyPage from './pages/MyPage'
import OnboardingPage from './pages/OnboardingPage'
import ResultPage from './pages/ResultPage'
import ReviewPage from './pages/ReviewPage'

// 화면 경로. 기능 ID는 frontend/AGENTS.md의 담당 기능 표 기준.
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<HomePage />} /> {/* 홈 시안 1 + 내 라이브러리 */}
        <Route path="/onboarding" element={<OnboardingPage />} /> {/* F-01~F-03 */}
        <Route path="/inspect/link" element={<LinkInspectPage />} /> {/* F-06 */}
        <Route path="/inspect/capture" element={<CaptureInspectPage />} /> {/* F-05 */}
        <Route path="/result/:id" element={<ResultPage />} /> {/* F-08, F-09, F-13, F-14 */}
        <Route path="/history" element={<HistoryPage />} /> {/* F-15 */}
        <Route path="/review/:id" element={<ReviewPage />} /> {/* F-17 */}
        <Route path="/mypage" element={<MyPage />} /> {/* F-04 */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
