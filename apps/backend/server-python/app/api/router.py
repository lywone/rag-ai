from fastapi import APIRouter

from app.modules.auth.router import router as auth_router
from app.modules.documents.router import router as documents_router
from app.modules.knowledge_bases.router import router as knowledge_bases_router
from app.modules.knowledge_qa.router import router as knowledge_qa_router
from app.modules.retrieval.router import router as retrieval_router
from app.modules.service_calls.router import router as service_calls_router
from app.modules.users.router import router as users_router

api_router = APIRouter(prefix="/api")
api_router.include_router(users_router)
api_router.include_router(auth_router)
api_router.include_router(knowledge_bases_router)
api_router.include_router(documents_router)
api_router.include_router(retrieval_router)
api_router.include_router(knowledge_qa_router)
api_router.include_router(service_calls_router)
