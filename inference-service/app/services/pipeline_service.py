from app.core.durations import LabelTimer
from app.core.rules import (
    evaluate_alcohol_violation,
    evaluate_distraction_violation,
    evaluate_emotion_violation,
)
from app.core.schemas import FrameInferRequest
from app.runtime.model_registry import emotion_recognizer, fatigue_detector, yolo_detector
from app.utils.image import decode_base64_image

_emotion_timer = LabelTimer()


def infer_from_frame(payload: FrameInferRequest):
    frame = decode_base64_image(payload.imageBase64)
    detections = yolo_detector.predict(frame, session_id=payload.sessionId, timestamp=payload.timestamp)
    emotion = emotion_recognizer.predict(frame)
    label = emotion.get("label")
    has_face = emotion.get("preprocess", {}).get("faceCropApplied", False)
    labels = {label} if label and has_face else set()
    durations = _emotion_timer.update(payload.sessionId, labels, payload.timestamp)
    emotion["durationSec"] = durations.get(label, 0.0)
    fatigue = fatigue_detector.predict(
        frame,
        session_id=payload.sessionId,
        continuous_drive_hours=payload.continuousDriveHours,
    )

    emotion_violation = evaluate_emotion_violation(emotion)
    distraction_violation = evaluate_distraction_violation(detections)
    # 等级按最长持续时间计算，类别和置信度也必须取自同一目标。
    primary = max(detections, key=lambda d: (d["durationSec"], d["confidence"]), default={})
    alcohol_violation = evaluate_alcohol_violation({})

    fatigue_type = fatigue.get("type") or "fatigue_monitor"
    fatigue_label = fatigue.get("label") or fatigue_type
    fatigue_level = fatigue.get("level", "正常")
    fatigue_status = {
        "正常": "正常", "预警": "轻微疲劳", "轻度疲劳": "轻微疲劳", "轻度": "轻微疲劳",
        "疲劳": "疲劳", "中度": "疲劳", "严重疲劳": "严重疲劳", "严重": "严重疲劳",
    }.get(fatigue_level, fatigue_level)

    violations = [
        {
            "category": "fatigue",
            "type": fatigue_type,
            "label": fatigue_label,
            "level": fatigue_level,
            "status": fatigue_status,
            "confidence": 0.95 if fatigue_level != "正常" else 0.7,
            "remark": "尚在校准或观察阶段" if not fatigue.get("metrics", {}).get("observationReady", False) else None,
        },
        {
            "category": "alcohol",
            "type": "alcohol_detection",
            "label": alcohol_violation["status"],
            "level": alcohol_violation["level"],
            "status": alcohol_violation["status"],
            "confidence": 0.99,
        },
        {
            "category": "emotion",
            "type": emotion.get("type") or emotion.get("label") or "emotion",
            "label": emotion.get("label") or "unknown",
            "level": emotion_violation["level"],
            "status": emotion_violation["status"],
            "confidence": emotion.get("confidence", 0.0),
        },
        {
            "category": "distraction",
            "type": primary.get("className", "distraction_detection"),
            "label": primary.get("className", distraction_violation["status"]),
            "level": distraction_violation["level"],
            "status": distraction_violation["status"],
            "confidence": primary.get("confidence", 0.0),
        },
    ]

    return {
        "detection": detections,
        "emotion": emotion,
        "fatigue": fatigue,
        "violations": violations,
    }
