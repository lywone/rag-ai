import pytest
from pydantic import ValidationError

from app.common.schemas import ChunkStrategy
from app.modules.documents.schemas import UploadDocumentOptions
from app.modules.retrieval.schemas import RetrievalKnowledgeBase, RetrievalSearch


def test_document_options_require_overlap_less_than_size() -> None:
    with pytest.raises(ValidationError, match="重叠长度必须小于切片长度"):
        UploadDocumentOptions(chunk_size=100, chunk_overlap=100)


def test_document_options_use_expected_defaults() -> None:
    options = UploadDocumentOptions()

    assert options.strategy == ChunkStrategy.INTELLIGENT
    assert options.chunk_size == 1000
    assert options.chunk_overlap == 100


def test_retrieval_rejects_duplicate_knowledge_bases() -> None:
    knowledge_base = RetrievalKnowledgeBase(knowledge_base_id=1, weight=1)

    with pytest.raises(ValidationError, match="知识库不能重复"):
        RetrievalSearch(query="test", knowledge_bases=[knowledge_base, knowledge_base])


def test_retrieval_serializes_camel_case_contract() -> None:
    body = RetrievalSearch(
        query="  测试问题  ",
        knowledge_bases=[RetrievalKnowledgeBase(knowledge_base_id=1, weight=0.8)],
    )

    serialized = body.model_dump(by_alias=True)
    assert body.query == "测试问题"
    assert serialized["topK"] == 10
    assert serialized["knowledgeBases"][0]["knowledgeBaseId"] == 1
    assert "rerankModel" not in serialized
