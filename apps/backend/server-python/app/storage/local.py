import asyncio
from pathlib import Path
from uuid import uuid4

import aiofiles
from fastapi import UploadFile

from app.core.exceptions import BadRequestError


class LocalFileStorage:
    def __init__(self, root: Path, max_size_bytes: int) -> None:
        self.root = root.resolve()
        self.max_size_bytes = max_size_bytes

    async def save(self, upload: UploadFile, suffix: str) -> tuple[Path, int]:
        self.root.mkdir(parents=True, exist_ok=True)
        destination = self.root / f"{uuid4()}{suffix}"
        size = 0
        try:
            async with aiofiles.open(destination, "xb") as output:
                while chunk := await upload.read(1024 * 1024):
                    size += len(chunk)
                    if size > self.max_size_bytes:
                        raise BadRequestError("文档大小不能超过 50 MB")
                    await output.write(chunk)
        except Exception:
            destination.unlink(missing_ok=True)
            raise
        finally:
            await upload.close()
        return destination, size

    async def delete(self, path: str | Path) -> None:
        await asyncio.to_thread(Path(path).unlink, missing_ok=True)
