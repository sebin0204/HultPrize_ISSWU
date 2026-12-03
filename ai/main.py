"""AI 분석 서비스. 실행: uvicorn main:app --port 8000

현재는 mock 단계(개발 순서 1번): /analyze가 docs/api.md 2-2 예시를 그대로 돌려줌.
"""

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

from codes import ErrorCode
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
    responses={400: {"model": ErrorResponse}},
)
async def analyze(req: AnalyzeRequest) -> AnalyzeResponse:
    return MOCK_RESPONSE


@app.get("/health", response_model=HealthResponse)
async def health() -> HealthResponse:
    return HealthResponse(status="ok")
