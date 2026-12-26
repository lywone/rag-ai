import asyncio
from io import BytesIO
from pathlib import Path

import pytest
from fastapi import UploadFile

from app.core.exceptions import BadRequestError
from app.storage.local import LocalFileStorage


@pytest.mark.asyncio
async def test_local_storage_streams_upload(tmp_path: Path) -> None:
    upload = UploadFile(filename="test.md", file=BytesIO(b"document-content"))
    storage = LocalFileStorage(tmp_path, max_size_bytes=1024)

    path, size = await storage.save(upload, ".md")

    assert size == 16
    assert await asyncio.to_thread(path.read_bytes) == b"document-content"


@pytest.mark.asyncio
async def test_local_storage_removes_oversized_upload(tmp_path: Path) -> None:
    upload = UploadFile(filename="test.md", file=BytesIO(b"too-large"))
    storage = LocalFileStorage(tmp_path, max_size_bytes=3)

    with pytest.raises(BadRequestError, match="50 MB"):
        await storage.save(upload, ".md")

    assert await asyncio.to_thread(lambda: list(tmp_path.iterdir())) == []
