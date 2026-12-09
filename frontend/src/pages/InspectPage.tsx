import { useState, type ChangeEvent, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { api } from '../api'
import type { InspectionResult } from '../api/types'
import ErrorNotice from '../components/ErrorNotice'

// docs/api.md 1-3, AI 서버 한도와 같게 맞춘다: 최대 5장, 장당 8MB, PNG/JPEG/WEBP
const MAX_IMAGES = 5
const MAX_IMAGE_BYTES = 8 * 1024 * 1024
const IMAGE_TYPES = ['image/png', 'image/jpeg', 'image/webp']

// F-05(캡처), F-06(링크) 검사 입력. 둘 다 지원한다.
export default function InspectPage() {
  const navigate = useNavigate()
  const [url, setUrl] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [productName, setProductName] = useState('')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [fileError, setFileError] = useState('')

  // 분석에 몇 초~수십 초 걸릴 수 있어 요청 중에는 로딩 화면을 보여 준다
  const run = async (request: () => Promise<InspectionResult>) => {
    setLoading(true)
    setError(null)
    try {
      const result = await request()
      navigate(`/result/${result.inspectionId}`)
    } catch (e) {
      setError(e)
      setLoading(false)
    }
  }

  const onUrlSubmit = (e: FormEvent) => {
    e.preventDefault()
    if (url.trim()) void run(() => api.inspectByUrl(url.trim()))
  }

  const onFiles = (e: ChangeEvent<HTMLInputElement>) => {
    const picked = Array.from(e.target.files ?? [])
    if (picked.length > MAX_IMAGES) return setFileError(`이미지는 최대 ${MAX_IMAGES}장까지 올릴 수 있어요.`)
    if (picked.some((f) => !IMAGE_TYPES.includes(f.type))) return setFileError('PNG, JPEG, WEBP 이미지만 올릴 수 있어요.')
    if (picked.some((f) => f.size > MAX_IMAGE_BYTES)) return setFileError('이미지는 한 장당 8MB까지 올릴 수 있어요.')
    setFileError('')
    setFiles(picked)
  }

  if (loading) {
    return (
      <div>
        <h1>분석하는 중이에요</h1>
        <p className="muted">상품 정보와 후기를 살펴보고 있어요. 길면 1분 정도 걸릴 수 있어요.</p>
      </div>
    )
  }

  return (
    <div>
      <h1>이 옷, 괜찮을까요?</h1>
      <form onSubmit={onUrlSubmit}>
        <h2>상품 링크로 검사</h2>
        <input type="url" placeholder="상품 링크를 붙여 넣어 주세요" value={url} onChange={(e) => setUrl(e.target.value)} />
        <p className="muted">지원 쇼핑몰: 29CM (그 밖의 쇼핑몰은 캡처로 검사해 주세요)</p>
        <button type="submit" className="btn" disabled={!url.trim()}>링크로 검사하기</button>
      </form>

      <section id="capture">
        <h2>캡처로 검사</h2>
        <p className="muted">소재란·상세페이지·후기 캡처를 올려 주세요. (최대 {MAX_IMAGES}장)</p>
        <input type="file" accept={IMAGE_TYPES.join(',')} multiple onChange={onFiles} />
        {fileError && <p className="error">{fileError}</p>}
        <input type="text" placeholder="상품명 (선택)" value={productName} onChange={(e) => setProductName(e.target.value)} />
        <div className="row">
          <button
            type="button"
            className="btn"
            disabled={files.length === 0}
            onClick={() => void run(() => api.inspectByCapture(files, productName.trim() || undefined))}
          >
            캡처로 검사하기
          </button>
        </div>
      </section>
      <ErrorNotice error={error} />
    </div>
  )
}
