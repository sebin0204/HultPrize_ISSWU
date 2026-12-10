import { useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import ErrorNotice from '../components/ErrorNotice'
import { startSession } from '../auth'

// F-24 로그인 (docs/api.md 1-8). 와이어프레임이 없어 다른 입력 화면과 같은 틀로 만들었다.
// 로그인 실패는 서버 message('이메일 또는 비밀번호가 맞지 않아요')를 그대로 보여 준다
export default function LoginPage() {
  const navigate = useNavigate()
  const [email, setEmail] = useState('')
  const [password, setPassword] = useState('')
  const [sending, setSending] = useState(false)
  const [error, setError] = useState<unknown>(null)

  const submit = async (e: FormEvent) => {
    e.preventDefault()
    setSending(true)
    setError(null)
    try {
      const res = await api.login({ email: email.trim(), password })
      startSession(res.accessToken, { signedUp: false })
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
        로그인
      </div>
      <form className="page-pad auth-form" onSubmit={submit}>
        <label>
          이메일
          <input className="field" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} required />
        </label>
        <label>
          비밀번호
          <input className="field" type="password" autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} required />
        </label>
        <ErrorNotice error={error} />
        <button type="submit" className="btn" disabled={sending || !email.trim() || !password}>
          {sending ? '로그인 중…' : '로그인'}
        </button>
        <p className="auth-switch">
          아직 계정이 없나요? <Link to="/signup" replace>회원가입</Link>
        </p>
      </form>
    </div>
  )
}
