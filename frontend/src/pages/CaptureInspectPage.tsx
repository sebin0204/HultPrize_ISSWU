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
const STEPS = ['사진 읽는 중', '리뷰 분석 중', '내 프로필과 비교 중']

// F-05 캡쳐 사진으로 자세히보기. 이 화면의 와이어프레임은 아직 없어 링크 화면과 같은 틀로 만들었다.
// 상품명 입력칸은 두지 않는다. 이름을 못 읽으면 BE가 소재 + 옷 종류로 만든다 (api.md 1-3, 1-4).
export default function CaptureInspectPage() {
  const navigate = useNavigate()
  const { phase, activeStep, error, start, cancel } = useInspectRun()
  const [files, setFiles] = useState<File[]>([])
  const [fileError, setFileError] = useState('')

  const previews = useMemo(() => files.map((f) => URL.createObjectURL(f)), [files])
  useEffect(() => () => previews.forEach((u) => URL.revokeObjectURL(u)), [previews])

  // 고른 사진은 기존 목록 뒤에 더한다. 합쳐서 5장을 넘으면 더하지 않는다
  const onFiles = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? [])
    e.target.value = '' // 같은 사진을 지운 뒤 다시 고를 수 있게 비운다
    if (files.length + picked.length > MAX_IMAGES) return setFileError(`이미지는 최대 ${MAX_IMAGES}장까지 올릴 수 있어요.`)
    if (picked.some((f) => !IMAGE_TYPES.includes(f.type))) return setFileError('PNG, JPEG, WEBP 이미지만 올릴 수 있어요.')
    if (picked.some((f) => f.size > MAX_IMAGE_BYTES)) return setFileError('이미지는 한 장당 8MB까지 올릴 수 있어요.')
    setFileError('')
    setFiles([...files, ...picked])
  }

  const removeFile = (index: number) => {
    setFileError('')
    setFiles(files.filter((_, i) => i !== index))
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
        {/* 시안이 오기 전 임시 배치. 업로드·썸네일 삭제·촬영 안내만 정리본(디자인 합의 5번)대로 넣었다 */}
        <label className="dropzone">
          <ImageIcon color="#a8a8a8" size={32} />
          <b>소재란·상세페이지·후기 캡처를 올려 주세요</b>
          <span className="caption">최대 {MAX_IMAGES}장 ({files.length}/{MAX_IMAGES}) · PNG, JPEG, WEBP · 장당 8MB</span>
          <input type="file" accept={IMAGE_TYPES.join(',')} multiple disabled={files.length >= MAX_IMAGES} onChange={onFiles} />
        </label>
        {previews.length > 0 && (
          <div className="thumbs">
            {previews.map((src, i) => (
              <div key={src} className="thumb">
                <img src={src} alt={`올린 사진 ${i + 1}`} />
                <button type="button" aria-label={`사진 ${i + 1} 삭제`} onClick={() => removeFile(i)}>×</button>
              </div>
            ))}
          </div>
        )}
        {fileError && <p className="error">{fileError}</p>}
        <ul className="capture-tips">
          <li>소재 표기(혼용률)가 보이는 화면</li>
          <li>상품 상세 설명</li>
          <li>리뷰 화면</li>
        </ul>
        <ErrorNotice error={error} />
      </div>
      <div className="bottom-bar">
        <button
          type="button"
          className="btn"
          disabled={files.length === 0}
          onClick={() => void start((signal) => api.inspectByCapture(files, undefined, signal))}
        >
          상품 정보 확인하기
        </button>
      </div>
    </div>
  )
}
