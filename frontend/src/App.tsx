import { Navigate, Route, Routes } from 'react-router-dom'
import Layout from './components/Layout'
import HistoryPage from './pages/HistoryPage'
import InspectPage from './pages/InspectPage'
import MyPage from './pages/MyPage'
import OnboardingPage from './pages/OnboardingPage'
import ResultPage from './pages/ResultPage'

// 화면 경로. 기능 ID는 frontend/AGENTS.md의 담당 기능 표 기준.
export default function App() {
  return (
    <Routes>
      <Route element={<Layout />}>
        <Route path="/" element={<Navigate to="/onboarding" replace />} />
        <Route path="/onboarding" element={<OnboardingPage />} /> {/* F-01~F-03 */}
        <Route path="/inspect" element={<InspectPage />} /> {/* F-05, F-06 */}
        <Route path="/result/:id" element={<ResultPage />} /> {/* F-08, F-09, F-13, F-14 */}
        <Route path="/history" element={<HistoryPage />} /> {/* F-15 */}
        <Route path="/mypage" element={<MyPage />} /> {/* F-04 */}
        <Route path="*" element={<Navigate to="/" replace />} />
      </Route>
    </Routes>
  )
}
