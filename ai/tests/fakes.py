"""테스트용 가짜 openai. 실제 openai 패키지와 네트워크 없이 LLM 호출 코드를 확인할 때 씀."""

import types
from unittest import mock
from unittest.mock import AsyncMock


def chat_response(content="{}", refusal=None, finish_reason="stop"):
    message = types.SimpleNamespace(content=content, refusal=refusal)
    return types.SimpleNamespace(choices=[types.SimpleNamespace(message=message, finish_reason=finish_reason)])


def fake_openai(response=None, error=None):
    """(openai 모듈 대역, chat.completions.create 대역)을 돌려줌.

    error는 가짜 APIError 클래스를 받아 예외 객체를 만드는 함수. 주면 create가 그 예외를 일으킴.
    """

    class FakeAPIError(Exception):
        pass

    create = AsyncMock(side_effect=error(FakeAPIError) if error else None, return_value=response)
    client = mock.Mock()
    client.chat.completions.create = create
    module = types.SimpleNamespace(APIError=FakeAPIError, AsyncOpenAI=mock.Mock(return_value=client))
    return module, create
