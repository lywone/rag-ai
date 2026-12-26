from app.common.schemas import ApiModel
from app.modules.retrieval.schemas import RetrievalResult, RetrievalSearch


class KnowledgeQaData(ApiModel):
    query: str
    answer: str
    sources: list[RetrievalResult]
    params: RetrievalSearch
