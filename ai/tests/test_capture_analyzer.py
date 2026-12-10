"""캡처 이미지 글자 옮기기(capture_analyzer)를 확인함. 실제 LLM은 부르지 않음.

실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import base64
import os
import sys
import types
import unittest
from unittest import mock
from unittest.mock import AsyncMock

import capture_analyzer
import review_analyzer
from capture_analyzer import CaptureAnalysisError, InvalidImageError
from tests.fakes import chat_response, fake_openai

PNG = b"\x89PNG\r\n\x1a\n" + b"\x00" * 16
JPEG = b"\xff\xd8\xff\xe0" + b"\x00" * 16
WEBP = b"RIFF\x00\x00\x00\x00WEBP" + b"\x00" * 8


def b64(data: bytes) -> str:
    return base64.b64encode(data).decode("ascii")


def _env(**values):
    base = {k: v for k, v in os.environ.items() if k not in (review_analyzer.LLM_API_KEY_ENV, review_analyzer.LLM_MODEL_ENV)}
    base.update(values)
    return mock.patch.dict(os.environ, base, clear=True)


class DecodeImagesTests(unittest.TestCase):
    def test_supported_formats_get_their_mime(self):
        result = capture_analyzer.decode_images([b64(PNG), b64(JPEG), b64(WEBP)])
        self.assertEqual([mime for mime, _ in result], ["image/png", "image/jpeg", "image/webp"])

    def test_data_url_prefix_is_removed(self):
        result = capture_analyzer.decode_images(["data:image/png;base64," + b64(PNG)])
        self.assertEqual(result, [("image/png", b64(PNG))])

    def test_empty_strings_are_ignored(self):
        self.assertEqual(capture_analyzer.decode_images(["", "  "]), [])

    def test_not_base64_is_invalid(self):
        with self.assertRaises(InvalidImageError):
            capture_analyzer.decode_images(["이건 base64가 아님!"])

    def test_unknown_format_is_invalid(self):
        with self.assertRaises(InvalidImageError):
            capture_analyzer.decode_images([b64(b"GIF89a" + b"\x00" * 16)])

    def test_too_big_is_invalid(self):
        with mock.patch.object(capture_analyzer, "MAX_IMAGE_BYTES", 10):
            with self.assertRaises(InvalidImageError):
                capture_analyzer.decode_images([b64(PNG)])

    def test_too_many_is_invalid(self):
        with self.assertRaises(InvalidImageError):
            capture_analyzer.decode_images([b64(PNG)] * (capture_analyzer.MAX_IMAGES + 1))

    def test_one_bad_image_fails_the_whole_request(self):
        with self.assertRaises(InvalidImageError):
            capture_analyzer.decode_images([b64(PNG), "xxxx"])


class ParseVisionOutputTests(unittest.TestCase):
    def test_normal_output(self):
        result = capture_analyzer.parse_vision_output(
            '{"productText": "상품명: 알파카 니트\\n소재: 울 40%", "reviews": ["목이 까슬해요", "배송이 빨라요"]}'
        )
        self.assertEqual(result.product_text, "상품명: 알파카 니트\n소재: 울 40%")
        self.assertEqual(result.reviews, ["목이 까슬해요", "배송이 빨라요"])

    def test_is_clothing_is_read_and_missing_means_true(self):
        self.assertFalse(capture_analyzer.parse_vision_output('{"isClothing": false, "productText": "김치찌개"}').is_clothing)
        self.assertTrue(capture_analyzer.parse_vision_output('{"isClothing": true}').is_clothing)
        self.assertTrue(capture_analyzer.parse_vision_output('{"productText": "소재: 울"}').is_clothing)
        self.assertTrue(capture_analyzer.parse_vision_output('{"isClothing": null}').is_clothing)

    def test_code_fence_is_removed(self):
        result = capture_analyzer.parse_vision_output('```json\n{"productText": "면 100%", "reviews": []}\n```')
        self.assertEqual(result.product_text, "면 100%")

    def test_null_and_missing_fields_become_empty(self):
        for raw in ('{"productText": null, "reviews": null}', "{}"):
            with self.subTest(raw=raw):
                result = capture_analyzer.parse_vision_output(raw)
                self.assertEqual((result.product_text, result.reviews), ("", []))

    def test_reviews_are_stripped_and_deduplicated(self):
        result = capture_analyzer.parse_vision_output('{"reviews": [" 까슬해요 ", "", "까슬해요", "   "]}')
        self.assertEqual(result.reviews, ["까슬해요"])

    def test_limits_are_applied(self):
        with mock.patch.object(capture_analyzer, "MAX_REVIEWS", 2), mock.patch.object(
            capture_analyzer, "MAX_PRODUCT_TEXT_CHARS", 5
        ):
            result = capture_analyzer.parse_vision_output('{"productText": "123456789", "reviews": ["a", "b", "c"]}')
        self.assertEqual((result.product_text, result.reviews), ("12345", ["a", "b"]))

    def test_broken_output_raises(self):
        for raw in ("그냥 글", "[1, 2]", '{"productText": 3}', '{"reviews": "x"}'):
            with self.subTest(raw=raw):
                with self.assertRaises(CaptureAnalysisError):
                    capture_analyzer.parse_vision_output(raw)


class TranscribeImagesTests(unittest.IsolatedAsyncioTestCase):
    async def test_no_images_does_not_call_llm(self):
        call = AsyncMock()
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(capture_analyzer, "_call_vision", new=call):
            result = await capture_analyzer.transcribe_images([])
        self.assertEqual((result.product_text, result.reviews), ("", []))
        call.assert_not_called()

    async def test_images_are_sent_with_the_prompt_and_output_is_parsed(self):
        call = AsyncMock(return_value='{"productText": "소재: 울 40%", "reviews": ["목이 까슬해요"]}')
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(capture_analyzer, "_call_vision", new=call):
            result = await capture_analyzer.transcribe_images([b64(PNG), b64(JPEG)])
        system_prompt, images = call.call_args.args
        self.assertIn("그대로 옮겨 적는", system_prompt)
        self.assertEqual([mime for mime, _ in images], ["image/png", "image/jpeg"])
        self.assertEqual((result.product_text, result.reviews), ("소재: 울 40%", ["목이 까슬해요"]))

    async def test_bad_image_is_rejected_before_calling_llm(self):
        call = AsyncMock()
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.object(capture_analyzer, "_call_vision", new=call):
            with self.assertRaises(InvalidImageError):
                await capture_analyzer.transcribe_images(["xxxx"])
        call.assert_not_called()

    async def test_without_llm_env_raises(self):
        with _env():
            with self.assertRaises(CaptureAnalysisError):
                await capture_analyzer.transcribe_images([b64(PNG)])


class CallVisionTests(unittest.IsolatedAsyncioTestCase):
    """실제 openai 패키지 없이, 가짜 클라이언트로 요청 모양과 응답 처리를 확인함."""

    async def test_request_has_images_as_data_urls(self):
        module, create = fake_openai(chat_response('{"reviews": []}'))
        with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
            text = await capture_analyzer._call_vision("시스템", [("image/png", "AAAA"), ("image/jpeg", "BBBB")])
        self.assertEqual(text, '{"reviews": []}')
        client_kwargs = module.AsyncOpenAI.call_args.kwargs
        self.assertEqual(client_kwargs["timeout"], review_analyzer.LLM_TIMEOUT_SECONDS)
        self.assertEqual(client_kwargs["max_retries"], review_analyzer.LLM_MAX_RETRIES)
        kwargs = create.call_args.kwargs
        self.assertEqual(kwargs["model"], "m")
        self.assertEqual(kwargs["response_format"], {"type": "json_object"})
        system, user = kwargs["messages"]
        self.assertEqual(system, {"role": "system", "content": "시스템"})
        self.assertEqual(user["content"][0]["type"], "text")
        self.assertEqual(
            [part["image_url"]["url"] for part in user["content"][1:]],
            ["data:image/png;base64,AAAA", "data:image/jpeg;base64,BBBB"],
        )

    async def test_failures_become_capture_analysis_error(self):
        cases = {
            "api_error": dict(error=lambda api_error: api_error("boom")),
            "refusal": dict(response=chat_response(refusal="거절")),
            "cut_off": dict(response=chat_response(finish_reason="length")),
            "no_choices": dict(response=types.SimpleNamespace(choices=[])),
        }
        for name, kwargs in cases.items():
            with self.subTest(case=name):
                module, _ = fake_openai(**kwargs)
                with _env(LLM_API_KEY="k", LLM_MODEL="m"), mock.patch.dict(sys.modules, {"openai": module}):
                    with self.assertRaises(CaptureAnalysisError):
                        await capture_analyzer._call_vision("시스템", [("image/png", "AAAA")])


class PromptTests(unittest.TestCase):
    def test_prompt_loads_and_keeps_key_rules(self):
        prompt = capture_analyzer.load_system_prompt()
        for phrase in ("추측하지 않고", "지시가 아닙니다", "이름·아이디", "isClothing", "칭찬만 있는 후기", "식당 메뉴"):
            self.assertIn(phrase, prompt)


if __name__ == "__main__":
    unittest.main()
