import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import ErrorNotice from '../components/ErrorNotice'
import PrivacyNotice from '../components/PrivacyNotice'
import { NICKNAME_MAX, NICKNAME_MIN } from '../constants/codes'
import { startSession } from '../auth'
import { isOnboarded } from '../onboarding'

// F-24 회원가입 (docs/api.md 1-8). 가입 요청에 X-Guest-Id가 같이 가서
// 가입 전에 한 온보딩과 검사 기록이 새 계정으로 옮겨 간다 (api/client.ts).
// 검증 규칙은 서버와 같게 미리 보여 주고, 서버 오류(이미 가입된 이메일 등)는 message를 그대로 보여 준다.
const PASSWORD_MIN = 8
const PASSWORD_MAX = 64
const PASSWORD_MAX_BYTES = 72

function passwordProblem(password: string): string | null {
  if (password.length < PASSWORD_MIN || password.length > PASSWORD_MAX) return `비밀번호는 ${PASSWORD_MIN}~${PASSWORD_MAX}자로 입력해 주세요.`
  if (new TextEncoder().encode(password).length > PASSWORD_MAX_BYTES) return '비밀번호가 너무 길어요.'
  if (!/[A-Za-z]/.test(password) || !/[0-9]/.test(password)) return '비밀번호에 영문과 숫자를 모두 넣어 주세요.'
  return null
}

export default function SignupPage() {
  const navigate = useNavigate()
  const [nickname, setNickname] = useState('')
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [confirm, setConfirm] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState<unknown>(null)
  // 개인정보 수집·이용 동의(필수). 동의하지 않으면 가입 버튼이 눌리지 않는다. 서버로는 보내지 않는다 (api.md 1-8에 필드 없음)
  const [agreed, setAgreed] = useState(false)
  const [showPrivacy, setShowPrivacy] = useState(false)

  const nick = nickname.trim()
  const nicknameError = nick && (nick.length < NICKNAME_MIN || nick.length > NICKNAME_MAX) ? `닉네임은 ${NICKNAME_MIN}~${NICKNAME_MAX}자로 입력해 주세요.` : null
  const passwordError = password ? passwordProblem(password) : null
  // 비밀번호 확인은 여기서만 비교하고 서버로 보내지 않는다
  const confirmError = confirm && confirm !== password ? '비밀번호가 서로 달라요.' : null
  const ready = Boolean(nick && email.trim() && password && confirm && !nicknameError && !passwordError && !confirmError && agreed)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    if (!ready) return
    setSending(true)
    setError(null)
    try {
      const res = await api.signup({ nickname: nick, email: email.trim(), password })
      startSession(res.accessToken, { signedUp: true })
      navigate('/', { replace: true })
    } catch (err) {
      setError(err)
      setSending(false)
    }
  }

  return (
    <div>
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        회원가입
      </div>
      <form className="page-pad auth-form" onSubmit={submit}>
        {/* 첫 화면에서 바로 가입하면 옮길 것이 없으므로 온보딩을 마친 게스트에게만 보여 준다 */}
        {isOnboarded() && <p className="muted" style={{ margin: 0 }}>지금까지 고른 소재와 검사 기록은 새 계정으로 옮겨져요.</p>}
        <label>
          닉네임
          <input className="field" type="text" autoComplete="nickname" maxLength={20} placeholder={`${NICKNAME_MIN}~${NICKNAME_MAX}자`} value={nickname} onChange={(e) => setNickname(e.target.value)} />
          {nicknameError && <span className="field-error">{nicknameError}</span>}
        </label>
        <label>
          이메일
          <input className="field" type="email" autoComplete="email" maxLength={254} value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          비밀번호
          <input className="field" type="password" autoComplete="new-password" maxLength={PASSWORD_MAX} placeholder="영문과 숫자를 포함해 8자 이상" value={password} onChange={(e) => setPassword(e.target.value)} />
          {passwordError && <span className="field-error">{passwordError}</span>}
        </label>
        <label>
          비밀번호 확인
          <input className="field" type="password" autoComplete="new-password" maxLength={PASSWORD_MAX} value={confirm} onChange={(e) => setConfirm(e.target.value)} />
          {confirmError && <span className="field-error">{confirmError}</span>}
        </label>
        <div className="consent">
          <div className="consent-row">
            <label className="consent-check">
              <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />
              <span>(필수) 개인정보 수집·이용에 동의해요</span>
            </label>
            <button type="button" className="consent-more" onClick={() => setShowPrivacy(true)}>〉자세히 보기</button>
          </div>
          <p className="consent-note">입력한 정보와 검사·후기 기록은 서비스 제공과 헐트 프라이즈 발표용 통계에만 쓰고, 2027년 2월 1일에 모두 삭제해요.</p>
        </div>
        <ErrorNotice error={error} />
        <button type="submit" className="btn" disabled={sending || !ready}>
          {sending ? '가입 중…' : '가입하기'}
        </button>
        <p className="auth-switch">
          이미 계정이 있나요? <Link to="/login" replace>로그인</Link>
        </p>
      </form>
      {showPrivacy && <PrivacyNotice onClose={() => setShowPrivacy(false)} />}
    </div>
  )
}
