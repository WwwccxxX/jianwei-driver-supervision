from collections import defaultdict
from threading import Lock
from typing import Any, Dict

from app.adapters.fatigue.fatigue_engine import FatigueEngine


class FatigueDetectionAdapter:
    def __init__(self):
        self._session_detectors: dict[str, FatigueEngine] = defaultdict(FatigueEngine)
        self._session_locks: dict[str, Lock] = defaultdict(Lock)

    def _resolve_session_key(self, session_id: str | None) -> str:
        return session_id or "__anonymous__"

    def _get_detector(self, session_id: str | None) -> FatigueEngine:
        return self._session_detectors[self._resolve_session_key(session_id)]

    def _derive_event_meta(self, analysis: Dict[str, Any], metrics: Dict[str, Any]) -> tuple[str, str]:
        alerts = [str(item) for item in (analysis.get("alerts") or []) if item]
        warnings = [str(item) for item in (analysis.get("warnings") or []) if item]
        fatigue_level = analysis.get("fatigueLevel", "正常")
        if fatigue_level == "正常":
            return "fatigue_monitor", "正常"
        is_severe = fatigue_level in {"严重疲劳", "严重"}
        # 同帧有多条提示时，优先采用与引擎最终等级一致的触发项。
        messages = alerts + warnings
        matched = [msg for msg in messages if msg.startswith(f"{fatigue_level}：")]
        combined = " ".join(matched or messages)

        # 样本不足时比例也可能很高。由引擎统一判断窗口和比例阈值。
        if "PERCLOS" in combined:
            return "perclos", "PERCLOS过高" if is_severe else "闭眼时间异常（PERCLOS过高）"
        if "单次闭眼" in combined:
            return "eyes_closed", "闭眼时间过长"
        if "眨眼" in combined:
            return "blink", "眨眼频率异常"
        if "哈欠" in combined:
            return "yawn", "频繁打哈欠"
        if "点头" in combined:
            return "nodding", "点头瞌睡"
        if "头部" in combined or "姿态" in combined or metrics.get("headPitchDurationSec") or metrics.get("headRollDurationSec"):
            return "head_pose", "头部姿态异常"
        if (metrics.get("eyeCloseDurationSec") or 0) >= 1:
            return "eyes_closed", "闭眼时间过长"
        return "fatigue_monitor", analysis.get("fatigueLevel", "正常")

    def predict(self, frame, session_id=None, continuous_drive_hours: float | None = None) -> Dict[str, Any]:
        session_key = self._resolve_session_key(session_id)
        detector = self._session_detectors[session_key]
        with self._session_locks[session_key]:
            analysis = detector.infer(frame, continuous_drive_hours=continuous_drive_hours or 0.0)
        metrics = {
            "eyeCloseDurationSec": analysis.get("eyeCloseDurationSec"),
            "blinkFreqPerMinute": analysis.get("blinkFreqPerMinute"),
            "perclos": analysis.get("perclos"),
            "yawnFreqPerMinute": analysis.get("yawnFreqPerMinute"),
            "nodFreqPerMinute": analysis.get("nodFreqPerMinute"),
            "headPitchDiff": analysis.get("headPitchDiff"),
            "headRollDiff": analysis.get("headRollDiff"),
            "headPitchDurationSec": analysis.get("headPitchDurationSec"),
            "headRollDurationSec": analysis.get("headRollDurationSec"),
            "continuousDriveHours": analysis.get("continuousDriveHours", 0.0),
            "ear": analysis.get("ear"),
            "mar": analysis.get("mar"),
            "pitch": analysis.get("pitch"),
            "roll": analysis.get("roll"),
            "pitchBaseline": analysis.get("pitchBaseline"),
            "rollBaseline": analysis.get("rollBaseline"),
            "headPoseValid": analysis.get("headPoseValid", False),
            "calibrated": analysis.get("calibrated", False),
            "faceDetected": analysis.get("faceDetected", False),
            "calibrationInProgress": analysis.get("calibrationInProgress", False),
            "observationReady": analysis.get("observationReady", False),
            "observedFrameCount": analysis.get("observedFrameCount", 0),
            "observedDurationSec": analysis.get("observedDurationSec", 0.0),
            "earThreshold": detector.EYE_AR_THRESH,
            "marThreshold": detector.MAR_THRESH,
        }
        event_type, event_label = self._derive_event_meta(analysis, metrics)
        return {
            "category": "fatigue",
            "type": analysis.get("eventType", event_type),
            "label": analysis.get("eventLabel", event_label),
            "isFatigue": analysis.get("fatigueLevel", "正常") != "正常",
            "level": analysis.get("fatigueLevel", "正常"),
            "alerts": analysis.get("alerts", []),
            "ruleHits": analysis.get("ruleHits", []),
            "metrics": metrics,
            "analysisWarnings": analysis.get("warnings", []),
            "fatigueRawLevel": analysis.get("fatigueRawLevel", analysis.get("fatigueLevel", "正常")),
            "sessionId": session_id,
        }
