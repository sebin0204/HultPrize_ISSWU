"""AI 분석 서비스. 실행: uvicorn main:app --port 8000

- LLM_API_KEY 또는 LLM_MODEL 없음: /analyze가 docs/api.md 2-2 예시(mock)를 그대로 돌려줌
- 둘 다 있음(OpenAI): 리뷰 분석(F-07) 결과로 detected의 REVIEW 항목을 채움.
  productText가 있으면 상품명·소재·PRODUCT 근거는 규칙 기반 분석(product_analyzer)으로 채움.
  productText가 없으면(캡처 검사 등) 상품 정보(F-05)는 아직 mock 값을 씀.
  축 점수는 위에서 만든 materials·detected로 계산함(axis_scorer, 기준: prompts/axis_scoring.md)
"""

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

import axis_scorer
import product_analyzer
import review_analyzer
from codes import ErrorCode, EvidenceSource
from schemas import AnalyzeRequest, AnalyzeResponse, ErrorResponse, HealthResponse

app = FastAPI(title="ISSWU AI 분석 서비스", version="0.1.0-mock")

# docs/api.md 2-2 예시 그대로
MOCK_RESPONSE = AnalyzeResponse.model_validate(
    {
        "productName": "울 혼방 라운드 니트",
        "materials": [
            {"code": "WOOL", "percent": 30},
            {"code": "ACRYLIC", "percent": 70},
        ],
        "detected": [
            {"code": "WOOL", "source": "PRODUCT", "evidence": "울 30%"},
            {"code": "WOOL", "source": "REVIEW", "evidence": "입으면 목이 까슬해요"},
            {"code": "NECK_TAG", "source": "REVIEW", "evidence": "목 뒤 태그가 따가워서 잘랐어요"},
        ],
        "axisScores": {"ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2},
    }
)


@app.exception_handler(RequestValidationError)
async def validation_exception_handler(request: Request, exc: RequestValidationError) -> JSONResponse:
    body = ErrorResponse(code=ErrorCode.INVALID_INPUT, message="요청 형식이 잘못되었어요.")
    return JSONResponse(status_code=400, content=body.model_dump(mode="json"))


@app.post(
    "/analyze",
    response_model=AnalyzeResponse,
    responses={400: {"model": ErrorResponse}, 502: {"model": ErrorResponse}},
)
async def analyze(req: AnalyzeRequest):
    if not review_analyzer.llm_enabled():
        return MOCK_RESPONSE

    try:
        review_detected = await review_analyzer.analyze_reviews(req.reviews, req.productText)
    except review_analyzer.ReviewAnalysisError:
        body = ErrorResponse(code=ErrorCode.ANALYSIS_FAILED, message="분석에 실패했어요. 잠시 후 다시 시도해 주세요.")
        return JSONResponse(status_code=502, content=body.model_dump(mode="json"))

    if req.productText.strip():
        product = product_analyzer.analyze_product_text(req.productText)
        product_name, materials, product_detected = product.product_name, product.materials, product.detected
    else:
        # 상품 설명이 없으면(캡처 검사 등) F-05 전까지 상품 정보 근거는 mock 값 유지
        product_name, materials = MOCK_RESPONSE.productName, MOCK_RESPONSE.materials
        product_detected = [d for d in MOCK_RESPONSE.detected if d.source == EvidenceSource.PRODUCT]

    detected = product_detected + review_detected
    return AnalyzeResponse(
        productName=product_name,
        materials=materials,
        detected=detected,
        axisScores=axis_scorer.compute_axis_scores(materials, detected),
    )


@app.get("/health", response_model=HealthResponse)
async def health() -> HealthResponse:
    return HealthResponse(status="ok")
