"""AI 분석 서비스. 실행: uvicorn main:app --port 8000

- productText, images, reviews가 모두 비어 있으면 400 INVALID_INPUT (키 유무와 관계없이)
- 이미지에서 옮긴 글(productText, reviews)이 하나도 없고 요청에도 글이 없으면 400 INVALID_INPUT
  (글자 없는 이미지가 "전부 안심"으로 나오지 않게 함. 글자는 있는데 걸리는 게 없으면 정상 안심)
- LLM_API_KEY 또는 LLM_MODEL 없음: /analyze가 docs/api.md 2-2 예시(mock)를 그대로 돌려줌
- 둘 다 있음(OpenAI): 이미지가 있으면 먼저 글자로 옮김(F-05, capture_analyzer).
  리뷰 분석(F-07)으로 detected의 REVIEW 항목을, 규칙 기반 상품 분석(product_analyzer)으로
  상품명·소재·PRODUCT 근거를 채움. 요청의 productText·reviews에 이미지에서 옮긴 글을 합쳐서 씀.
  상품 글자가 하나도 없으면 productName·category는 null, materials·PRODUCT 근거는 빈 목록.
  productName은 이름이 분명할 때만(`상품명:` 줄, 또는 요청 글의 짧은 첫 줄) 주고 아니면 null. category는 글에 적힌 옷 종류.
  materials는 읽은 소재를 표기 순서대로 전부 담음(codes.md에 없는 소재는 code null, 비율을 모르면 percent null).
  축 점수는 위에서 만든 materials·detected로 계산함(axis_scorer, 기준: prompts/axis_scoring.md)
- /classify-discomfort (F-17, api.md 2-4): 착용 후기 직접 입력 문장을 후기 불편 항목 16개 중 하나로 분류함.
  키나 모델이 없으면 {"code": null}. 입력 문장은 로그에 남기지 않음
- /classify-garment (F-27, api.md 2-5): 상품 이름을 옷 종류 9개 중 하나로 분류함.
  키워드로 먼저 찾고, 없을 때만 LLM(4초, 재시도 없음)에 물음. 키나 모델이 없으면 {"garmentType": null}
"""

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse

import axis_scorer
import capture_analyzer
import discomfort_classifier
import garment_classifier
import product_analyzer
import review_analyzer
from codes import ErrorCode
from schemas import (
    AnalyzeRequest,
    AnalyzeResponse,
    ClassifyDiscomfortRequest,
    ClassifyDiscomfortResponse,
    ClassifyGarmentRequest,
    ClassifyGarmentResponse,
    ErrorResponse,
    HealthResponse,
)

app = FastAPI(title="ISSWU AI 분석 서비스", version="0.1.0-mock")

# docs/api.md 2-2 예시 그대로
MOCK_RESPONSE = AnalyzeResponse.model_validate(
    {
        "productName": "울 혼방 라운드 니트",
        "category": "니트",
        "materials": [
            {"code": "WOOL", "name": "울", "percent": 30},
            {"code": "ACRYLIC", "name": "아크릴", "percent": 60},
            {"code": None, "name": "면", "percent": 10},
        ],
        "detected": [
            {"code": "WOOL", "source": "PRODUCT", "evidence": "울 30%"},
            {"code": "WOOL", "source": "REVIEW", "evidence": "입으면 목이 까슬해요"},
            {"code": "NECK_TAG", "source": "REVIEW", "evidence": "목 뒤 태그가 따가워서 잘랐어요"},
        ],
        "axisScores": {"ROUGHNESS": 4, "PRESSURE": 1, "WEIGHT": 2, "SEAM": 1, "TAG": 3, "HEAT": 2},
    }
)


ANALYSIS_FAILED_MESSAGE = "분석에 실패했어요. 잠시 후 다시 시도해 주세요."
# 프론트가 message를 그대로 보여 주므로 사용자에게 읽히는 문장으로 씀
# docs/api.md 1-3: 글자를 못 읽은 캡처와 옷과 무관한 캡처는 같은 문구
NO_TEXT_FOUND_MESSAGE = "옷 상품 정보나 후기가 보이는 화면을 올려 주세요"
NOT_CLOTHING_MESSAGE = NO_TEXT_FOUND_MESSAGE


def _error_response(status_code: int, code: ErrorCode, message: str) -> JSONResponse:
    body = ErrorResponse(code=code, message=message)
    return JSONResponse(status_code=status_code, content=body.model_dump(mode="json"))


def _is_empty_request(req: AnalyzeRequest) -> bool:
    """productText, images, reviews가 모두 비었거나 공백뿐이면 분석할 것이 없음."""
    return not (
        req.productText.strip()
        or any(image.strip() for image in req.images)
        or any(review.strip() for review in req.reviews)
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
    if _is_empty_request(req):
        return _error_response(400, ErrorCode.INVALID_INPUT, "분석할 내용이 없어요.")

    if not review_analyzer.llm_enabled():
        return MOCK_RESPONSE

    try:
        capture = await capture_analyzer.transcribe_images(req.images)
    except capture_analyzer.InvalidImageError:
        return _error_response(400, ErrorCode.INVALID_INPUT, "이미지 형식이 잘못되었어요.")
    except capture_analyzer.CaptureAnalysisError:
        return _error_response(502, ErrorCode.ANALYSIS_FAILED, ANALYSIS_FAILED_MESSAGE)

    # 식당 메뉴처럼 옷과 상관없는 캡처는 "전부 안심"이 되지 않게 돌려보냄.
    # 칭찬만 있는 옷 후기, 소재가 안 보이는 옷 상품 화면은 옷 화면이라 정상으로 받음.
    # 요청에 BE가 보낸 글이 따로 있으면 그것으로 분석함
    if not capture.is_clothing and not req.productText.strip() and not any(r.strip() for r in req.reviews):
        return _error_response(400, ErrorCode.INVALID_INPUT, NOT_CLOTHING_MESSAGE)

    # 요청의 글과 이미지에서 옮긴 글을 합쳐서 분석함
    product_text = "\n".join(text for text in (req.productText.strip(), capture.product_text) if text)
    reviews = req.reviews + capture.reviews

    # 글자가 하나도 없으면 분석할 근거가 없어 "전부 안심"이 되어 버리므로 돌려보냄
    if not product_text and not any(review.strip() for review in reviews):
        return _error_response(400, ErrorCode.INVALID_INPUT, NO_TEXT_FOUND_MESSAGE)

    try:
        review_detected = await review_analyzer.analyze_reviews(reviews, product_text)
    except review_analyzer.ReviewAnalysisError:
        return _error_response(502, ErrorCode.ANALYSIS_FAILED, ANALYSIS_FAILED_MESSAGE)

    if product_text:
        # 첫 줄을 이름으로 보는 규칙은 요청 글(BE가 보낸 상품 글)에만 씀. 글이 캡처에서 옮긴 것뿐이면
        # 이름이 분명할 때만 있는 '상품명:' 줄로만 이름을 정함 (설명 문장 일부가 이름이 되는 것 막기)
        product = product_analyzer.analyze_product_text(
            product_text, allow_first_line_name=bool(req.productText.strip())
        )
        product_name, category = product.product_name, product.category
        materials, product_detected = product.materials, product.detected
    else:
        product_name, category, materials, product_detected = None, None, [], []

    # 리뷰의 소재 코드는 상품 정보에서 찾은 소재일 때만 남김 (기모 아닌 옷의 "털 빠짐" → BRUSHED 막기)
    review_detected = review_analyzer.keep_materials_in_product(
        review_detected, product_analyzer.material_codes(materials, product_detected)
    )
    detected = product_detected + review_detected
    return AnalyzeResponse(
        productName=product_name,
        category=category,
        materials=materials,
        detected=detected,
        axisScores=axis_scorer.compute_axis_scores(materials, detected),
    )


@app.post(
    "/classify-discomfort",
    response_model=ClassifyDiscomfortResponse,
    responses={400: {"model": ErrorResponse}, 502: {"model": ErrorResponse}},
)
async def classify_discomfort(req: ClassifyDiscomfortRequest):
    if not discomfort_classifier.is_valid_text(req.text):
        return _error_response(
            400, ErrorCode.INVALID_INPUT, f"내용을 1~{discomfort_classifier.MAX_TEXT_LENGTH}자로 적어 주세요."
        )

    if not review_analyzer.llm_enabled():
        return ClassifyDiscomfortResponse(code=None)

    try:
        code = await discomfort_classifier.classify(req.text)
    except discomfort_classifier.DiscomfortClassificationError:
        return _error_response(502, ErrorCode.ANALYSIS_FAILED, ANALYSIS_FAILED_MESSAGE)
    return ClassifyDiscomfortResponse(code=code)


@app.post(
    "/classify-garment",
    response_model=ClassifyGarmentResponse,
    responses={400: {"model": ErrorResponse}, 502: {"model": ErrorResponse}},
)
async def classify_garment(req: ClassifyGarmentRequest):
    if not garment_classifier.is_valid_name(req.name):
        return _error_response(
            400, ErrorCode.INVALID_INPUT, f"상품 이름을 1~{garment_classifier.MAX_NAME_LENGTH}자로 보내 주세요."
        )

    # api.md 2-5: 키나 모델이 없으면(mock) null
    if not review_analyzer.llm_enabled():
        return ClassifyGarmentResponse(garmentType=None)

    try:
        garment_type = await garment_classifier.classify(req.name, use_llm=True)
    except garment_classifier.GarmentClassificationError:
        return _error_response(502, ErrorCode.ANALYSIS_FAILED, ANALYSIS_FAILED_MESSAGE)
    return ClassifyGarmentResponse(garmentType=garment_type)


@app.get("/health", response_model=HealthResponse)
async def health() -> HealthResponse:
    return HealthResponse(status="ok")
