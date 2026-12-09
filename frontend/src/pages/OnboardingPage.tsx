import { useNavigate } from 'react-router-dom'
import ProfileEditor from '../components/ProfileEditor'

// F-01~F-03 온보딩
export default function OnboardingPage() {
  const navigate = useNavigate()
  return (
    <div>
      <h1>어떤 촉감이 힘드신가요?</h1>
      <p className="muted">싫은 소재와 구조·부위를 골라 주세요. 나중에 마이페이지에서 바꿀 수 있어요.</p>
      <ProfileEditor submitLabel="시작하기" allowSkip onDone={() => navigate('/inspect')} />
    </div>
  )
}
