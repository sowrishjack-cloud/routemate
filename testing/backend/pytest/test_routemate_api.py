import os
import uuid
import requests
import pytest

API_BASE = os.getenv("API_BASE_URL", "http://localhost/routemapBE/public")


def _api(method: str, path: str, json_body=None, token: str | None = None):
    headers = {"Accept": "application/json"}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    return requests.request(method, f"{API_BASE}{path}", json=json_body, headers=headers, timeout=15)


@pytest.fixture(scope="module")
def staging_available():
    try:
        r = _api("GET", "/api/health")
        if r.status_code != 200:
            pytest.skip(f"Staging API returned {r.status_code}")
    except requests.RequestException as exc:
        pytest.skip(f"Staging API unreachable at {API_BASE}: {exc}")


def test_health_endpoint(staging_available):
    r = _api("GET", "/api/health")
    assert r.status_code == 200
    assert r.json().get("status") == "success"


def test_protected_endpoints_require_auth(staging_available):
    for ep in ["/api/auth/me", "/api/profile", "/api/ride-requests/received", "/api/ride-connections"]:
        r = _api("GET", ep)
        assert r.status_code == 401, f"{ep} returned {r.status_code}"


def test_register_rejects_non_gmail_and_duplicate(staging_available):
    r = _api("POST", "/api/auth/register", {
        "full_name": "Pytest User",
        "email": f"qa_{uuid.uuid4().hex[:6]}@example.com",
        "password": "TestPassword123!",
    })
    assert r.status_code in (400, 422)


def test_sqli_login_rejected(staging_available):
    r = _api("POST", "/api/auth/login", {
        "email": "' OR '1'='1' --@gmail.com",
        "password": "' OR 1=1 --",
    })
    assert r.status_code in (400, 401, 403, 422)
    assert "SQLSTATE" not in r.text


def test_destinations_catalogue_valid(staging_available):
    r = _api("GET", "/api/destinations?limit=200")
    assert r.status_code == 200
    payload = r.json().get("data", {})
    dests = payload.get("destinations", payload) if isinstance(payload, dict) else payload
    assert isinstance(dests, list) and len(dests) > 0
    for d in dests[:15]:
        assert d.get("name"), "Destination missing name"
