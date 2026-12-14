import { useEffect, useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api } from '../api'
import { getToken } from '../api/client'
import type { AuthUser } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'
import ProfileEditor from '../components/ProfileEditor'
import { NICKNAME_MAX, NICKNAME_MIN } from '../constants/codes'
import { endSession } from '../auth'

// F-04 마이페이지: 프로필 수정 + F-24 계정(로그인·가입·로그아웃, 닉네임 변경 api.md 1-8) + F-17 내 착용 기록 카드
export default function MyPage() {
  const navigate = useNavigate()
  const [saved, setSaved] = useState(false)
  const [me, setMe] = useState<AuthUser | null>(null)
  // 내 착용 기록 카드의 후기 개수 (api.md 1-9). 못 불러오면 false
  const [reviewCount, setReviewCount] = useState<number | null | false>(null)
  const loggedIn = getToken() !== null
  // 닉네임 변경. 편집 중이면 입력값, 아니면 null
  const [nickDraft, setNickDraft] = useState<string | null>(null)
  const [nickSaving, setNickSaving] = useState(false)
  const [nickError, setNickError] = useState<unknown>(null)
  const trimmed = nickDraft?.trim() ?? ''
  const nickProblem = nickDraft !== null && (trimmed.length < NICKNAME_MIN || trimmed.length > NICKNAME_MAX)
    ? `닉네임은 ${NICKNAME_MIN}~${NICKNAME_MAX}자로 입력해 주세요.`
    : null

  const saveNickname = async () => {
    if (nickProblem || !trimmed) return
    setNickSaving(true)
    setNickError(null)
    try {
      setMe(await api.updateNickname(trimmed))
      setNickDraft(null)
    } catch (e) {
      setNickError(e)
    } finally {
      setNickSaving(false)
    }
  }

  useEffect(() => {
    if (loggedIn) api.getMe().then(setMe).catch(() => setMe(null))
  }, [loggedIn])

  useEffect(() => {
    api.listWearReviews().then((res) => setReviewCount(res.reviews.length)).catch(() => setReviewCount(false))
  }, [])

  const logout = () => {
    endSession()
    navigate('/', { replace: true })
  }

  return (
    <div className="page-pad" style={{ paddingBottom: 40 }}>
      <h1 className="h1">마이페이지</h1>

      <section className="account">
        {loggedIn ? (
          <>
            {nickDraft === null ? (
              <>
                <div>
                  <b>{me ? `${me.nickname}님` : '불러오는 중…'}</b>
                  {me && <span className="muted">{me.email}</span>}
                  {me && (
                    <button type="button" className="link-underline nick-edit" onClick={() => { setNickError(null); setNickDraft(me.nickname) }}>
                      닉네임 변경
                    </button>
                  )}
                </div>
                <button type="button" className="btn small gray" onClick={logout}>로그아웃</button>
              </>
            ) : (
              <form className="nick-form" onSubmit={(e) => { e.preventDefault(); void saveNickname() }}>
                <label htmlFor="nick-input"><b>닉네임 변경</b></label>
                <input
                  id="nick-input"
                  className="field"
                  type="text"
                  autoComplete="nickname"
                  autoFocus
                  maxLength={20}
                  placeholder={`${NICKNAME_MIN}~${NICKNAME_MAX}자`}
                  value={nickDraft}
                  onChange={(e) => setNickDraft(e.target.value)}
                />
                {nickProblem && <p className="field-error">{nickProblem}</p>}
                <ErrorNotice error={nickError} />
                <p className="caption">후기를 공유했다면 바꾼 닉네임으로 보여요.</p>
                <div className="nick-actions">
                  <button type="button" className="btn small outline" onClick={() => setNickDraft(null)}>취소</button>
                  <button type="submit" className="btn small" disabled={Boolean(nickProblem) || nickSaving}>
                    {nickSaving ? '저장 중…' : '저장'}
                  </button>
                </div>
              </form>
            )}
          </>
        ) : (
          <>
            <p className="muted" style={{ margin: 0 }}>로그인하면 다른 기기에서도 내 기준과 검사 기록을 볼 수 있어요.</p>
            <div className="account-actions">
              <Link to="/login" className="btn small">로그인</Link>
              <Link to="/signup" className="btn small ghost">회원가입</Link>
            </div>
          </>
        )}
      </section>

      {/* F-17 내 착용 기록 (와이어프레임 B-1): 후기 개수 + 전체 보기 */}
      <Link to="/mypage/wear-reviews" className="wear-card">
        <span className="wear-card-head">
          <b>내 착용 기록</b>
          <span className="wear-card-more">전체 보기 ›</span>
        </span>
        <span className="muted">
          {reviewCount === null ? '불러오는 중…' : reviewCount === false ? '후기 개수를 불러오지 못했어요' : `후기 ${reviewCount}개`}
        </span>
      </Link>

      <ProfileEditor submitLabel="저장" onDone={() => setSaved(true)} />
      {saved && <p className="muted">저장했어요.</p>}
    </div>
  )
}
