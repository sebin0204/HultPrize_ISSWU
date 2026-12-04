"""ai/codes.py의 코드 목록이 docs/codes.md와 같은지 확인함. 코드를 바꿀 때는 docs를 먼저 고침.

(코드→축 연결표는 tests/test_axis_scorer.py에서 확인함)
실행 (ai 폴더에서): python -m unittest discover -s tests -t . -v
"""

import re
import unittest
from pathlib import Path

from codes import AxisCode, ErrorCode, EvidenceSource, TriggerCode

CODES_MD = Path(__file__).resolve().parents[2] / "docs" / "codes.md"
_ROW = re.compile(r"^\|\s*`([A-Z_]+)`\s*\|")


def codes_in_docs() -> dict:
    """제목 번호(예: '1', '2', '3-3', '5')별로 표의 첫 칸 코드를 모음. '### 1-1'은 '1'에도 들어감."""
    found = {}
    keys = []
    for line in CODES_MD.read_text(encoding="utf-8").splitlines():
        heading = re.match(r"^(#{2,3})\s+(\d+(?:-\d+)?)\.?\s", line)
        if heading:
            number = heading.group(2)
            keys = [number, number.split("-")[0]] if heading.group(1) == "###" else [number]
            continue
        if line.startswith("## "):
            keys = []
            continue
        row = _ROW.match(line)
        if row:
            for key in keys:
                found.setdefault(key, []).append(row.group(1))
    return found


class CodesSyncTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.docs = codes_in_docs()

    def test_trigger_codes_match_docs(self):
        self.assertEqual([c.value for c in TriggerCode], self.docs["1"])

    def test_axis_codes_match_docs(self):
        self.assertEqual([c.value for c in AxisCode], self.docs["2"])

    def test_evidence_sources_match_docs(self):
        self.assertEqual([c.value for c in EvidenceSource], self.docs["3-3"])

    def test_error_codes_are_in_docs(self):
        # AI 서버는 에러 코드 중 일부만 씀 (400 INVALID_INPUT, 502 ANALYSIS_FAILED)
        self.assertTrue({c.value for c in ErrorCode} <= set(self.docs["5"]))


if __name__ == "__main__":
    unittest.main()
