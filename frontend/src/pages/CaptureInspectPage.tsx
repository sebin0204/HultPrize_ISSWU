import { useEffect, useMemo, useRef, useState, type ChangeEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import { CaptureImageError, COUNT_MESSAGE, IMAGE_TYPES, MAX_IMAGES, prepareCapture } from '../captureImage'
import AnalyzingScreen from '../components/AnalyzingScreen'
import ErrorNotice from '../components/ErrorNotice'
import ExampleButtons from '../components/ExampleButtons'
import Hangers from '../components/Hangers'
import { BackIcon } from '../components/icons'
import { CAPTURE_EXAMPLES, loadCaptureExample } from '../constants/examples'
import { captureStepAtMs, useInspectRun } from '../useInspectRun'

const HANGER_LABELS = ['사진 업로드', '검사중', '검사 완료!']
const STEPS = ['캡처에서 글자 읽는 중', '감각 표현 찾아 분석하는 중', '내 프로필과 비교']

// F-05 캡쳐 사진으로 검사하기 (2차 와이어 '상품 링크로 10'). 최대 5장까지 올린다 (api.md 1-3).
// 상품명 입력칸은 두지 않는다. 이름을 못 읽으면 BE가 소재 + 옷 종류로 만든다 (api.md 1-3, 1-4).
export default function CaptureInspectPage() {
  const navigate = useNavigate()
  const { phase, activeStep, slow, error, start, cancel } = useInspectRun()
  const [files, setFiles] = useState<File[]>([])
  const [preparing, setPreparing] = useState(false)
  const [fileError, setFileError] = useState('')
  const fileInput = useRef<HTMLInputElement>(null)
  const alive = useRef(true)
  useEffect(() => {
    alive.current = true
    return () => { alive.current = false }
  }, [])

  const previews = useMemo(() => files.map((file) => URL.createObjectURL(file)), [files])
  useEffect(() => () => previews.forEach((url) => URL.revokeObjectURL(url)), [previews])

  const inspect = (images: File[]) =>
    void start((signal) => api.inspectByCapture(images, undefined, signal), captureStepAtMs(images.length))

  // 메모리를 아끼려고 한 장씩 차례로 줄인다. 못 쓰는 사진은 빼고 이유를 알려 준다
  const prepareAll = async (picked: File[]) => {
    const ready: File[] = []
    let message = ''
    for (const file of picked) {
      try {
        ready.push(await prepareCapture(file))
      } catch (e) {
        message = e instanceof CaptureImageError ? e.message : '사진을 불러오지 못했어요. 다시 골라 주세요.'
      }
    }
    return { ready, message }
  }

  const onFiles = async (e: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? [])
    e.target.value = '' // 같은 사진을 지운 뒤 다시 고를 수 있게 비운다
    if (picked.length === 0) return
    const room = MAX_IMAGES - files.length
    setFileError('')
    setPreparing(true)
    const { ready, message } = await prepareAll(picked.slice(0, room))
    if (!alive.current) return
    setFiles((prev) => [...prev, ...ready].slice(0, MAX_IMAGES))
    setFileError(message || (picked.length > room ? COUNT_MESSAGE : ''))
    setPreparing(false)
  }

  const onExample = async (index: number) => {
    setFileError('')
    setPreparing(true)
    try {
      const { ready, message } = await prepareAll(await loadCaptureExample(CAPTURE_EXAMPLES[index].files))
      if (!alive.current) return
      if (message) return setFileError(message)
      setFiles(ready)
      inspect(ready)
    } catch {
      if (alive.current) setFileError('예시를 불러오지 못했어요. 다시 눌러 주세요.')
    } finally {
      if (alive.current) setPreparing(false)
    }
  }

  if (phase !== 'input') {
    return (
      <AnalyzingScreen
        title="상품 정보를 확인하고 있어요"
        labels={HANGER_LABELS}
        steps={STEPS}
        activeStep={activeStep}
        slow={slow}
        done={phase === 'done'}
        onCancel={cancel}
      />
    )
  }

  // 와이어처럼 버튼은 늘 파란색. 사진이 없으면 누를 때 사진 고르기를 연다
  const submit = () => {
    if (files.length === 0) return fileInput.current?.click()
    inspect(files)
  }

  return (
    <div className="inspect-page">
      <div className="topbar">
        <button type="button" className="back" aria-label="뒤로" onClick={() => navigate(-1)}><BackIcon /></button>
        캡쳐 사진으로 검사하기
      </div>
      <Hangers current={0} labels={HANGER_LABELS} />
      <input
        ref={fileInput}
        id="capture-files"
        className="capture-input"
        type="file"
        multiple
        accept={IMAGE_TYPES.join(',')}
        disabled={preparing}
        aria-label="캡처 사진 고르기"
        onChange={(e) => void onFiles(e)}
      />
      {files.length > 0 ? (
        <ul className="capture-grid">
          {previews.map((src, i) => (
            <li key={src}>
              <img src={src} alt={`올린 캡처 ${i + 1}`} />
              <button type="button" aria-label={`캡처 ${i + 1} 삭제`} disabled={preparing} onClick={() => setFiles((prev) => prev.filter((_, n) => n !== i))}>×</button>
            </li>
          ))}
          {files.length < MAX_IMAGES && (
            <li><label className="capture-add" htmlFor="capture-files"><b aria-hidden>+</b>사진 추가</label></li>
          )}
        </ul>
      ) : (
        <label className="capture-drop" htmlFor="capture-files">
          {/* 와이어 '상품 링크로 10'의 회색 칸·점선·사진 아이콘 그대로 */}
          <svg width="260" height="260" viewBox="65 262 260 260" fill="none" aria-hidden>
            <rect x="65" y="262" width="260" height="260" rx="15" fill="#F0F0F0" />
            <rect x="123.75" y="293.75" width="142.5" height="142.5" rx="8.25" stroke="#A8A8A8" strokeWidth="1.5" strokeDasharray="9 9" />
            <path d="M201.75 378.5L190.541 367.291C189.276 366.026 187.224 366.026 185.959 367.291L176.906 376.344C174.865 378.385 171.375 376.939 171.375 374.053V344.615C171.375 342.826 172.826 341.375 174.615 341.375H215.385C217.174 341.375 218.625 342.826 218.625 344.615V378.5M195 371.75L202.834 363.916C204.099 362.651 206.151 362.651 207.416 363.916L217.676 374.176C218.284 374.784 218.625 375.608 218.625 376.467V385.385C218.625 387.174 217.174 388.625 215.385 388.625H174.615C172.826 388.625 171.375 387.174 171.375 385.385V371.75" stroke="#A8A8A8" strokeWidth="2.7" strokeLinecap="round" strokeLinejoin="round" />
            <path d="M189.938 353.188C189.938 355.983 187.671 358.25 184.875 358.25C182.079 358.25 179.812 355.983 179.812 353.188C179.812 350.392 182.079 348.125 184.875 348.125C187.671 348.125 189.938 350.392 189.938 353.188Z" stroke="#A8A8A8" strokeWidth="2.7" strokeLinecap="round" strokeLinejoin="round" />
          </svg>
          <span>이곳을 클릭해 사진 불러오기</span>
        </label>
      )}
      <p className="capture-hint" role="status">
        {preparing ? '사진을 준비하고 있어요…' : `${files.length}/${MAX_IMAGES}장 · 혼용률과 후기가 보이는 화면을 올려 주세요`}
      </p>
      <div style={{ padding: '0 34px' }}>
        {fileError && <p className="error" role="alert">{fileError}</p>}
        <ErrorNotice error={error} />
      </div>
      <ExampleButtons
        title="캡처가 없다면 예시로 해 보세요"
        labels={CAPTURE_EXAMPLES.map((e) => e.label)}
        disabled={preparing}
        onPick={(i) => void onExample(i)}
      />
      <button type="button" className="inspect-cta" disabled={preparing} onClick={submit}>
        상품 정보 확인하기
      </button>
    </div>
  )
}
