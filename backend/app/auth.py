import json
from functools import lru_cache
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
import firebase_admin
from firebase_admin import auth as firebase_auth, credentials
from .config import settings

_bearer = HTTPBearer(auto_error=False)


@lru_cache
def _firebase_app():
    if not settings.firebase_project_id:
        raise RuntimeError("FIREBASE_PROJECT_ID is not configured")
    try:
        return firebase_admin.get_app()
    except ValueError:
        if settings.firebase_service_account_json:
            info = json.loads(settings.firebase_service_account_json)
            cred = credentials.Certificate(info)
            options = {"projectId": settings.firebase_project_id}
            if settings.firebase_database_url:
                options["databaseURL"] = settings.firebase_database_url
            return firebase_admin.initialize_app(cred, options)
        options = {"projectId": settings.firebase_project_id}
        if settings.firebase_database_url:
            options["databaseURL"] = settings.firebase_database_url
        return firebase_admin.initialize_app(options=options)


async def current_user(credentials_header: HTTPAuthorizationCredentials | None = Depends(_bearer)) -> str:
    if credentials_header is None or credentials_header.scheme.lower() != "bearer":
        raise HTTPException(status_code=401, detail="Authentication required")
    try:
        app = _firebase_app()
        claims = firebase_auth.verify_id_token(credentials_header.credentials, app=app, check_revoked=True)
        uid = claims.get("uid") or claims.get("sub")
        if not uid:
            raise ValueError("Token has no subject")
        return str(uid)
    except Exception:
        raise HTTPException(status_code=401, detail="Invalid or expired authentication token") from None
