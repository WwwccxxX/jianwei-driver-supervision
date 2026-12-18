from threading import Lock

from fastapi import APIRouter

from app.core.schemas import FrameInferRequest, FrameInferResponse
from app.services.pipeline_service import infer_from_frame

router = APIRouter(prefix="/infer", tags=["infer"])
_model_lock = Lock()


@router.post("/frame", response_model=FrameInferResponse)
def infer_frame(payload: FrameInferRequest):
    # 多个会话共用表情识别的人脸检测器，同一时刻只向其提交一帧。
    with _model_lock:
        result = infer_from_frame(payload)
    return FrameInferResponse(success=True, data=result)
