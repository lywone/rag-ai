from __future__ import annotations

import asyncio
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Literal

import openpyxl
import xlrd
from langchain_community.document_loaders import CSVLoader, Docx2txtLoader, PyPDFLoader, TextLoader
from langchain_core.documents import Document
from langchain_text_splitters import CharacterTextSplitter, MarkdownTextSplitter, RecursiveCharacterTextSplitter, TextSplitter

from app.ai.errors import AiEngineError
from app.ai.image_understanding import ImageUnderstandingEngine
from app.common.schemas import ChunkStrategy

LoaderName = Literal["csv", "docx", "excel", "image", "pdf", "text"]
IMAGE_EXTENSIONS = {".jpeg", ".jpg", ".png", ".webp"}
TEXT_EXTENSIONS = {".md", ".markdown", ".txt"}


@dataclass(slots=True)
class DocumentChunkDraft:
    content: str
    metadata: dict[str, Any]


class DocumentProcessor:
    def __init__(self, image_engine: ImageUnderstandingEngine) -> None:
        self.image_engine = image_engine

    async def create_chunks(
        self,
        file_path: Path,
        file_name: str,
        mime_type: str,
        strategy: ChunkStrategy,
        chunk_size: int,
        chunk_overlap: int,
    ) -> list[DocumentChunkDraft]:
        extension = Path(file_name).suffix.lower()
        if extension in IMAGE_EXTENSIONS:
            content = await asyncio.to_thread(file_path.read_bytes)
            understood = await self.image_engine.understand(content, mime_type or f"image/{extension.removeprefix('.')}", file_name)
            documents = [Document(page_content=understood, metadata={"sourceName": file_name})]
            return self._split_documents(documents, "image", file_name, extension, strategy, chunk_size, chunk_overlap)

        try:
            documents, loader = await asyncio.to_thread(self._load_documents, file_path, extension, strategy)
        except AiEngineError:
            raise
        except Exception as error:
            raise AiEngineError("文档加载失败，请检查文件内容是否完整") from error
        return self._split_documents(documents, loader, file_name, extension, strategy, chunk_size, chunk_overlap)

    def _load_documents(self, file_path: Path, extension: str, strategy: ChunkStrategy) -> tuple[list[Document], LoaderName]:
        if extension in TEXT_EXTENSIONS:
            return TextLoader(str(file_path), encoding="utf-8", autodetect_encoding=True).load(), "text"
        if extension == ".csv":
            documents = CSVLoader(str(file_path), encoding="utf-8", autodetect_encoding=True).load()
            if strategy == ChunkStrategy.INTELLIGENT:
                documents = self._normalize_csv_rows(documents)
            return documents, "csv"
        if extension == ".docx":
            return Docx2txtLoader(str(file_path)).load(), "docx"
        if extension == ".pdf":
            return PyPDFLoader(str(file_path), mode="page").load(), "pdf"
        if extension in {".xlsx", ".xls"}:
            return self._load_spreadsheet(file_path, strategy == ChunkStrategy.INTELLIGENT), "excel"
        raise AiEngineError("暂不支持该文件格式，请上传 PDF、图片、Excel、Word 或 Markdown 文件")

    def _load_spreadsheet(self, file_path: Path, row_aware: bool) -> list[Document]:
        sheets = self._xlsx_sheets(file_path) if file_path.suffix.lower() == ".xlsx" else self._xls_sheets(file_path)
        documents: list[Document] = []
        for sheet_name, rows in sheets:
            non_empty_index = next((index for index, row in enumerate(rows) if any(self._cell_text(cell) for cell in row)), None)
            if non_empty_index is None:
                continue
            if not row_aware:
                content = "\n".join(",".join(self._cell_text(cell) for cell in row) for row in rows).strip()
                if content:
                    documents.append(Document(page_content=content, metadata={"sheetName": sheet_name, "source": str(file_path)}))
                continue
            headers = [self._cell_text(cell) or f"列{index + 1}" for index, cell in enumerate(rows[non_empty_index])]
            for row_number, row in enumerate(rows[non_empty_index + 1 :], start=non_empty_index + 2):
                fields = [f"{headers[index]}: {value}" for index, cell in enumerate(row) if (value := self._cell_text(cell))]
                if fields:
                    documents.append(
                        Document(
                            page_content=" | ".join(fields),
                            metadata={"rowNumber": row_number, "sheetName": sheet_name, "source": str(file_path)},
                        )
                    )
        return documents

    @staticmethod
    def _xlsx_sheets(file_path: Path) -> list[tuple[str, list[list[Any]]]]:
        workbook = openpyxl.load_workbook(file_path, read_only=True, data_only=True)
        try:
            return [(sheet.title, [list(row) for row in sheet.iter_rows(values_only=True)]) for sheet in workbook.worksheets]
        finally:
            workbook.close()

    @staticmethod
    def _xls_sheets(file_path: Path) -> list[tuple[str, list[list[Any]]]]:
        workbook = xlrd.open_workbook(file_path)
        return [(sheet.name, [sheet.row_values(index) for index in range(sheet.nrows)]) for sheet in workbook.sheets()]

    def _split_documents(
        self,
        documents: list[Document],
        loader: LoaderName,
        file_name: str,
        extension: str,
        strategy: ChunkStrategy,
        chunk_size: int,
        chunk_overlap: int,
    ) -> list[DocumentChunkDraft]:
        source_documents = self._to_page_documents(documents) if strategy == ChunkStrategy.PAGE else documents
        chunks = [
            document
            for document in self._splitter(strategy, extension, chunk_size, chunk_overlap).split_documents(source_documents)
            if document.page_content.strip()
        ]
        if not chunks:
            message = "图片文档没有可处理的文本内容" if loader == "image" else "文档没有可处理的文本内容"
            raise AiEngineError(message)
        return [
            DocumentChunkDraft(
                content=document.page_content.strip(),
                metadata={
                    "contentType": "text",
                    "loader": loader,
                    "strategy": strategy.value,
                    "chunkNo": index,
                    "sourceName": file_name,
                    **self._structural_metadata(document.metadata, loader, strategy, index),
                    **({"sectionNo": index + 1} if strategy == ChunkStrategy.HEADING else {}),
                },
            )
            for index, document in enumerate(chunks)
        ]

    @staticmethod
    def _splitter(strategy: ChunkStrategy, extension: str, chunk_size: int, chunk_overlap: int) -> TextSplitter:
        if strategy == ChunkStrategy.LENGTH:
            return CharacterTextSplitter(separator="", chunk_size=chunk_size, chunk_overlap=chunk_overlap)
        if strategy == ChunkStrategy.HEADING or (strategy == ChunkStrategy.INTELLIGENT and extension in {".md", ".markdown"}):
            return MarkdownTextSplitter(chunk_size=chunk_size, chunk_overlap=chunk_overlap)
        return RecursiveCharacterTextSplitter(
            separators=["\n\n", "\n", "。", "！", "？", "；", "，", " ", ""],
            chunk_size=chunk_size,
            chunk_overlap=chunk_overlap,
        )

    @staticmethod
    def _normalize_csv_rows(documents: list[Document]) -> list[Document]:
        normalized: list[Document] = []
        for index, document in enumerate(documents):
            fields = [field.strip() for field in document.page_content.splitlines() if field.strip()]
            normalized.append(Document(page_content=" | ".join(fields), metadata={**document.metadata, "rowNumber": index + 2}))
        return normalized

    @staticmethod
    def _to_page_documents(documents: list[Document]) -> list[Document]:
        pages: list[Document] = []
        for document_index, document in enumerate(documents):
            for page_index, content in enumerate(document.page_content.split("\f")):
                if content.strip():
                    pages.append(
                        Document(
                            page_content=content.strip(),
                            metadata={
                                **document.metadata,
                                "pageNo": DocumentProcessor._page_number(
                                    document.metadata,
                                    document_index + page_index,
                                ),
                            },
                        )
                    )
        return pages

    @staticmethod
    def _structural_metadata(metadata: dict[str, Any], loader: LoaderName, strategy: ChunkStrategy, fallback: int) -> dict[str, Any]:
        if loader == "excel" and strategy == ChunkStrategy.INTELLIGENT:
            return {"rowNumber": metadata.get("rowNumber"), "sheetName": metadata.get("sheetName")}
        if loader == "csv" and strategy == ChunkStrategy.INTELLIGENT:
            return {"rowNumber": metadata.get("rowNumber")}
        if strategy == ChunkStrategy.PAGE or (loader == "pdf" and strategy == ChunkStrategy.INTELLIGENT):
            return {"pageNo": DocumentProcessor._page_number(metadata, fallback)}
        return {}

    @staticmethod
    def _page_number(metadata: dict[str, Any], fallback: int) -> int:
        if isinstance(metadata.get("pageNo"), int):
            return int(metadata["pageNo"])
        if isinstance(metadata.get("page"), int):
            return int(metadata["page"]) + 1
        return fallback + 1

    @staticmethod
    def _cell_text(value: Any) -> str:
        return "" if value is None else str(value).strip()
