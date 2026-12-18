from fastapi import FastAPI

from app.api.routes_health import router as health_router
from app.api.routes_infer import router as infer_router

app = FastAPI(title="Jianwei Inference Service", version="0.1.0")
app.include_router(health_router)
app.include_router(infer_router)
