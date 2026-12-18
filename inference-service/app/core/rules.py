from typing import Any, Dict, List


def _severity_rank(level: str) -> int:
    return {
        "正常": 0,
        "轻度": 1,
        "严重": 2,
    }.get(level, 0)


def _max_level(levels: List[str]) -> str:
    if not levels:
        return "正常"
    return max(levels, key=_severity_rank)


def evaluate_fatigue(metrics: Dict[str, Any]) -> Dict[str, Any]:
    alerts: List[str] = []
    level_candidates: List[str] = []

    eye_close_duration = float(metrics.get("eyeCloseDurationSec") or 0)
    blink_freq = float(metrics.get("blinkFreqPerMinute") or 0)
    perclos = float(metrics.get("perclos") or 0)
    yawn_freq = float(metrics.get("yawnFreqPerMinute") or 0)
    nod_freq = float(metrics.get("nodFreqPerMinute") or 0)
    head_pitch_diff = float(metrics.get("headPitchDiff") or 0)
    head_roll_diff = abs(float(metrics.get("headRollDiff") or 0))
    head_pitch_duration = float(metrics.get("headPitchDurationSec") or 0)
    head_roll_duration = float(metrics.get("headRollDurationSec") or 0)
    continuous_drive_hours = float(metrics.get("continuousDriveHours") or 0)

    if eye_close_duration > 2:
        level_candidates.append("严重")
        alerts.append("单次闭眼时间超过2秒")
    elif eye_close_duration > 1:
        level_candidates.append("轻度")
        alerts.append("单次闭眼时间超过1秒")

    if blink_freq < 5:
        level_candidates.append("轻度")
        alerts.append("眨眼频率低于5次/分钟")
    elif blink_freq > 15:
        level_candidates.append("严重")
        alerts.append("眨眼频率高于15次/分钟")

    if perclos > 21.9:
        level_candidates.append("严重")
        alerts.append("PERCLOS 超过21.9%")
    elif perclos > 10:
        level_candidates.append("轻度")
        alerts.append("PERCLOS 超过10%")

    if yawn_freq > 5:
        level_candidates.append("严重")
        alerts.append("打哈欠频率超过5次/分钟")
    elif yawn_freq > 2:
        level_candidates.append("轻度")
        alerts.append("打哈欠频率超过2次/分钟")

    if head_pitch_diff >= 15 and head_pitch_duration > 0.5 and nod_freq > 3:
        level_candidates.append("轻度")
        alerts.append("点头同时满足偏差≥15度、持续>0.5秒且1分钟内超过3次")

    if head_pitch_diff >= 25 and head_pitch_duration > 1:
        level_candidates.append("轻度")
        alerts.append("头部前倾同时满足偏差≥25度且持续超过1秒")

    if head_roll_diff > 12 and head_roll_duration > 0.5:
        level_candidates.append("轻度")
        alerts.append("头部长时间侧倾同时满足Roll绝对偏差>12度且持续超过0.5秒")

    if continuous_drive_hours >= 4:
        level_candidates.append("轻度")
        alerts.append("连续驾驶时间超过4小时")

    level = _max_level(level_candidates)
    return {
        "isFatigue": level != "正常",
        "level": level,
        "alerts": alerts,
        "ruleHits": level_candidates,
    }


def evaluate_emotion_violation(emotion: Dict[str, Any]) -> Dict[str, Any]:
    label = emotion.get("label") or "unknown"
    duration_sec = float(emotion.get("durationSec") or 0)
    if label in {"angry", "sad", "fear", "disgust"} and duration_sec >= 3:
        return {"type": "危险情绪", "level": "严重", "status": "长时间愤怒/负面情绪"}
    if label in {"excited", "surprise"} and duration_sec >= 3:
        return {"type": "危险情绪", "level": "轻度", "status": "长时间兴奋情绪"}
    return {"type": "危险情绪", "level": "正常", "status": "其它情绪"}


def evaluate_distraction_violation(detections: List[Dict[str, Any]]) -> Dict[str, Any]:
    duration_sec = max([float(item.get("durationSec") or 0) for item in detections], default=0)
    if duration_sec >= 3:
        return {"type": "分心", "level": "严重", "status": "长时间"}
    if duration_sec > 0:
        return {"type": "分心", "level": "轻度", "status": "短时间"}
    return {"type": "分心", "level": "正常", "status": "无"}


def evaluate_alcohol_violation(metrics: Dict[str, Any]) -> Dict[str, Any]:
    has_alcohol = bool(metrics.get("alcoholDetected", False))
    if has_alcohol:
        return {"type": "酒驾", "level": "严重", "status": "有"}
    return {"type": "酒驾", "level": "正常", "status": "无"}
