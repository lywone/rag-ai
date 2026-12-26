from pathlib import Path
from typing import cast

import pytest
from openpyxl import Workbook

from app.ai.document_processor import DocumentProcessor
from app.ai.image_understanding import ImageUnderstandingEngine
from app.common.schemas import ChunkStrategy


class FakeImageUnderstandingEngine:
    async def understand(self, content: bytes, mime_type: str, file_name: str) -> str:
        assert content == b"image-content"
        assert mime_type == "image/png"
        assert file_name == "成绩.png"
        return "学生：张三\n成绩：95\n" * 10


@pytest.mark.asyncio
async def test_image_is_understood_then_split(tmp_path: Path) -> None:
    image = tmp_path / "image.png"
    image.write_bytes(b"image-content")
    processor = DocumentProcessor(cast(ImageUnderstandingEngine, FakeImageUnderstandingEngine()))

    chunks = await processor.create_chunks(
        image,
        "成绩.png",
        "image/png",
        ChunkStrategy.INTELLIGENT,
        100,
        10,
    )

    assert len(chunks) >= 2
    assert all(chunk.metadata["loader"] == "image" for chunk in chunks)
    assert all(chunk.metadata["contentType"] == "text" for chunk in chunks)
    assert "张三" in chunks[0].content


@pytest.mark.asyncio
async def test_intelligent_excel_strategy_preserves_rows(tmp_path: Path) -> None:
    spreadsheet = tmp_path / "scores.xlsx"
    workbook = Workbook()
    sheet = workbook.active
    sheet.title = "成绩"
    sheet.append(["姓名", "分数"])
    sheet.append(["张三", 95])
    sheet.append(["李四", 88])
    workbook.save(spreadsheet)
    workbook.close()
    processor = DocumentProcessor(cast(ImageUnderstandingEngine, FakeImageUnderstandingEngine()))

    chunks = await processor.create_chunks(
        spreadsheet,
        "成绩.xlsx",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        ChunkStrategy.INTELLIGENT,
        1000,
        100,
    )

    assert [chunk.metadata["rowNumber"] for chunk in chunks] == [2, 3]
    assert chunks[0].content == "姓名: 张三 | 分数: 95"
    assert chunks[1].content == "姓名: 李四 | 分数: 88"
