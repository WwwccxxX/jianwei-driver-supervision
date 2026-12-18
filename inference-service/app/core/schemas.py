from typing import Any, Dict, List, Optional

from pydantic import BaseModel, Field


class FrameInferRequest(BaseModel):
    imageBase64: str
    sessionId: Optional[str] = None
    timestamp: Optional[int] = None
    continuousDriveHours: Optional[float] = None


class DetectionItem(BaseModel):
    className: str
    confidence: float
    x1: float
    y1: float
    x2: float
    y2: float
    durationSec: float = 0.0


class EmotionResult(BaseModel):
    category: str = "emotion"
    type: str
    label: str
    labelIndex: int | None = None
    confidence: float
    scores: Dict[str, float] = Field(default_factory=dict)
    durationSec: float = 0.0
    preprocess: Dict[str, Any] = Field(default_factory=dict)


class FatigueResult(BaseModel):
    category: str = "fatigue"
    type: str
    label: str
    isFatigue: bool
    level: str
    metrics: Dict[str, Any] = Field(default_factory=dict)
    alerts: List[str] = Field(default_factory=list)
    ruleHits: List[str] = Field(default_factory=list)
    analysisWarnings: List[str] = Field(default_factory=list)
    fatigueRawLevel: str | None = None
    sessionId: Optional[str] = None


class ViolationItem(BaseModel):
    category: str
    type: str
    label: str
    level: str
    status: str
    confidence: float | None = None
    remark: str | None = None


class ViolationSummary(BaseModel):
    overallLevel: str
    severeCount: int
    mildCount: int


class FrameInferResponse(BaseModel):
    success: bool
    data: Dict[str, Any]
