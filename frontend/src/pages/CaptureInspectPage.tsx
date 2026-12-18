import { useEffect, useMemo, useRef, useState, type ChangeEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import Hangers from '../components/Hangers'
import { BackIcon } from '../components/icons'
import { useInspectRun } from '../useInspectRun'

// 사진은 1장만 올린다 (docs/wireframe-v2-notes.md 3장). 장당 8MB, PNG/JPEG/WEBP (api.md 1-3)
const MAX_IMAGE_BYTES = 8 * 1024 * 1024
const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']
const STEPS = ['사진 읽기', '상품에서 감각 표현 찾는 중', '내 프로필과 비교']

// F-05 캡쳐 사진으로 검사하기 (2차 와이어 '상품 링크로 10'). 와이어의 추가 사진 칸 4개와 그 안내 문구는 두지 않는다 (notes 3장).
// 상품명 입력칸은 두지 않는다. 이름을 못 읽으면 BE가 소재 + 옷 종류로 만든다 (api.md 1-3, 1-4).
export default function CaptureInspectPage() {
  const navigate = useNavigate()
  const { phase, activeStep, error, start, cancel } = useInspectRun()
  const [file, setFile] = useState<File | null>(null)
  const [fileError, setFileError] = useState('')
  const fileInput = useRef<HTMLInputElement>(null)

  const preview = useMemo(() => (file ? URL.createObjectURL(file) : null), [file])
  useEffect(() => () => { if (preview) URL.revokeObjectURL(preview) }, [preview])

  const onFile = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = e.target.files?.[0]
    e.target.value = '' // 같은 사진을 지운 뒤 다시 고를 수 있게 비운다
    if (!picked) return
    if (!IMAGE_TYPES.includes(picked.type)) return setFileError('PNG, JPEG, WEBP 이미지만 올릴 수 있어요.')
    if (picked.size > MAX_IMAGE_BYTES) return setFileError('이미지는 8MB까지 올릴 수 있어요.')
    setFileError('')
    setFile(picked)
  }

  if (phase !== 'input') {
    return (
      <AnalyzingScreen
        title="상품 정보를 확인하고 있어요"
        labels={['사진 업로드', '검사중', '검사 완료!']}
        steps={STEPS}
        activeStep={activeStep}
        done={phase === 'done'}
        onCancel={cancel}
      />
    )
  }

  // 와이어처럼 버튼은 늘 파란색. 사진이 없으면 누를 때 사진 고르기를 연다
  const submit = () => {
    if (!file) return fileInput.current?.click()
    void start((signal) => api.inspectByCapture([file], undefined, signal))
  }

  return (
    <div className="inspect-page">
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}><BackIcon /></button>
        캡쳐 사진으로 검사하기
      </div>
      <Hangers current={0} labels={['사진 업로드', '검사중', '검사 완료!']} />
      {preview ? (
        <div className="capture-drop capture-preview">
          <img src={preview} alt="올린 사진" />
          <button type="button" aria-label="사진 삭제" onClick={() => setFile(null)}>×</button>
        </div>
      ) : (
        <label className="capture-drop">
          {/* 와이어 '상품 링크로 10'의 회색 칸·점선·사진 아이콘 그대로 */}
          <svg width="260" height="260" viewBox="65 262 260 260" fill="none" aria-hidden>
            <rect x="65" y="262" width="260" height="260" rx="15" fill="#F0F0F0" />
            <rect x="123.75" y="293.75" width="142.5" height="142.5" rx="8.25" stroke="#A8A8A8" strokeWidth="1.5" strokeDasharray="9 9" />
            <path d="M201.75 378.5L190.541 367.291C189.276 366.026 187.224 366.026 185.959 367.291L176.906 376.344C174.865 378.385 171.375 376.939 171.375 374.053V344.615C171.375 342.826 172.826 341.375 174.615 341.375H215.385C217.174 341.375 218.625 342.826 218.625 344.615V378.5M195 371.75L202.834 363.916C204.099 362.651 206.151 362.651 207.416 363.916L217.676 374.176C218.284 374.784 218.625 375.608 218.625 376.467V385.385C218.625 387.174 217.174 388.625 215.385 388.625H174.615C172.826 388.625 171.375 387.174 171.375 385.385V371.75" stroke="#A8A8A8" strokeWidth="2.7" strokeLinecap="round" strokeLinejoin="round" />
            <path d="M189.938 353.188C189.938 355.983 187.671 358.25 184.875 358.25C182.079 358.25 179.812 355.983 179.812 353.188C179.812 350.392 182.079 348.125 184.875 348.125C187.671 348.125 189.938 350.392 189.938 353.188Z" stroke="#A8A8A8" strokeWidth="2.7" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
          <span>이곳을 클릭해 사진 불러오기</span>
          <input ref={fileInput} type="file" accept={IMAGE_TYPES.join(',')} onChange={onFile} />
        </label>
      )}
      <div style={{ padding: '0 65px' }}>
        {fileError && <p className="error">{fileError}</p>}
        <ErrorNotice error={error} />
      </div>
      <button type="button" className="inspect-cta" onClick={submit}>
        상품 정보 확인하기
      </button>
    </div>
  )
}
