from fastapi.testclient import TestClient

from app.main import app


def test_health() -> None:
    with TestClient(app) as client:
        response = client.get("/health")

    assert response.status_code == 200
    assert response.json()["status"] == "ok"


def test_api_health_compatibility_route() -> None:
    with TestClient(app) as client:
        response = client.get("/api/health")

    assert response.status_code == 200


def test_validation_error_uses_nest_compatible_shape() -> None:
    with TestClient(app) as client:
        response = client.post("/api/auth/login", json={"username": "x", "password": "short"})

    assert response.status_code == 400
    assert response.json()["error"] == "Bad Request"
    assert response.json()["statusCode"] == 400


def test_openapi_contains_compatible_routes() -> None:
    paths = app.openapi()["paths"]

    assert "/api/user/register" in paths
    assert "/api/auth/login" in paths
    assert "/api/knowledge-bases/{knowledge_base_id}/documents" in paths
    assert "/api/retrieval/search" in paths
    assert "/api/knowledge-qa/chat/stream" in paths
    assert "/api/service-calls/{service_call_id}/retrieval" in paths


def test_upload_form_uses_frontend_field_names() -> None:
    openapi = app.openapi()
    operation = openapi["paths"]["/api/knowledge-bases/{knowledge_base_id}/documents"]["post"]
    schema_ref = operation["requestBody"]["content"]["multipart/form-data"]["schema"]["$ref"]
    schema_name = schema_ref.rsplit("/", maxsplit=1)[-1]
    properties = openapi["components"]["schemas"][schema_name]["properties"]

    assert "chunkSize" in properties
    assert "chunkOverlap" in properties
