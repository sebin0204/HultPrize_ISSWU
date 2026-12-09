import { useEffect, useMemo, useState, type ChangeEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import { ImageIcon } from '../components/icons'
import { useInspectRun } from '../useInspectRun'

// docs/api.md 1-3, AI 서버 한도와 같게 맞춘다: 최대 5장, 장당 8MB, PNG/JPEG/WEBP
const MAX_IMAGES = 5
const MAX_IMAGE_BYTES = 8 * 1024 * 1024
const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']
const STEPS = ['캡쳐 사진 읽기', '소재·후기 글 찾는중', '내 프로필과 비교']

// F-05 캡쳐 사진으로 자세히보기. 이 화면의 와이어프레임은 아직 없어 링크 화면과 같은 틀로 만들었다.
export default function CaptureInspectPage() {
  const navigate = useNavigate()
  const { phase, activeStep, error, start, cancel } = useInspectRun()
  const [files, setFiles] = useState<File[]>([])
  const [productName, setProductName] = useState('')
  const [fileError, setFileError] = useState('')

  const previews = useMemo(() => files.map((f) => URL.createObjectURL(f)), [files])
  useEffect(() => () => previews.forEach((u) => URL.revokeObjectURL(u)), [previews])

  const onFiles = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? [])
    if (picked.length > MAX_IMAGES) return setFileError(`이미지는 최대 ${MAX_IMAGES}장까지 올릴 수 있어요.`)
    if (picked.some((f) => !IMAGE_TYPES.includes(f.type))) return setFileError('PNG, JPEG, WEBP 이미지만 올릴 수 있어요.')
    if (picked.some((f) => f.size > MAX_IMAGE_BYTES)) return setFileError('이미지는 한 장당 8MB까지 올릴 수 있어요.')
    setFileError('')
    setFiles(picked)
  }

  if (phase !== 'input') {
    return (
      <AnalyzingScreen
        title="사진 속 정보를 확인하고 있어요"
        labels={['사진 선택', '확인중', '확인 완료!']}
        steps={STEPS}
        activeStep={activeStep}
        done={phase === 'done'}
        doneTitle={'사진 속 정보를\n모두 분석했어요'}
        onCancel={cancel}
      />
    )
  }

  return (
    <div style={{ flex: 1, display: 'flex', flexDirection: 'column' }}>
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}>‹</button>
        캡쳐 사진으로 자세히보기
      </div>
      <div className="page-pad" style={{ flex: 1 }}>
        <label className="dropzone">
          <ImageIcon color="#a8a8a8" size={32} />
          <b>소재란·상세페이지·후기 캡처를 올려 주세요</b>
          <span className="caption">최대 {MAX_IMAGES}장 · PNG, JPEG, WEBP · 장당 8MB</span>
          <input type="file" accept={IMAGE_TYPES.join(',')} multiple onChange={onFiles} />
        </label>
        {previews.length > 0 && (
          <div className="thumbs">{previews.map((src) => <img key={src} src={src} alt="" />)}</div>
        )}
        {fileError && <p className="error">{fileError}</p>}
        <input
          className="field"
          type="text"
          style={{ marginTop: 16 }}
          placeholder="상품명 (선택)"
          value={productName}
          onChange={(e) => setProductName(e.target.value)}
        />
        <ErrorNotice error={error} />
      </div>
      <div className="bottom-bar">
        <button
          type="button"
          className="btn"
          disabled={files.length === 0}
          onClick={() => void start((signal) => api.inspectByCapture(files, productName.trim() || undefined, signal))}
        >
          상품 정보 확인하기
        </button>
      </div>
    </div>
  )
}
