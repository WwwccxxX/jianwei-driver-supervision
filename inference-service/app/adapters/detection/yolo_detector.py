from pathlib import Path
from typing import Any, Dict, List

from ultralytics import YOLO

from app.core.durations import LabelTimer
from app.core.config import (
    DETECTION_CONFIDENCE_THRESHOLD,
    DETECTION_WEIGHT_PATH,
    DETECTION_GENERAL_WEIGHT_PATH,
    DISTRACTION_TARGET_NAMES,
)


class YoloDetectionAdapter:
    def __init__(self, weight_path: Path = DETECTION_WEIGHT_PATH):
        self.smoke_weight_path = str(weight_path)
        self.general_weight_path = str(DETECTION_GENERAL_WEIGHT_PATH)
        self.smoke_model = YOLO(self.smoke_weight_path)
        same_weights = Path(weight_path).resolve() == Path(self.general_weight_path).resolve()
        self.general_model = self.smoke_model if same_weights else YOLO(self.general_weight_path)
        self.smoke_target_ids = [idx for idx, name in self.smoke_model.names.items() if name == "smoke"]
        self.general_target_ids = [idx for idx, name in self.general_model.names.items() if name in DISTRACTION_TARGET_NAMES and name != "smoke"]
        self._models = [(self.smoke_model, self.smoke_target_ids + self.general_target_ids)] if same_weights else [
            (self.smoke_model, self.smoke_target_ids),
            (self.general_model, self.general_target_ids),
        ]
        self._timer = LabelTimer(missing_ms=1000)

    def predict(self, frame, session_id: str | None = None, timestamp: int | None = None) -> List[Dict[str, Any]]:
        output: List[Dict[str, Any]] = []
        for model, target_ids in self._models:
            if not target_ids:
                continue
            results = model(frame, verbose=False, classes=target_ids, conf=DETECTION_CONFIDENCE_THRESHOLD)
            for result in results:
                boxes = getattr(result, "boxes", None)
                if boxes is None:
                    continue
                for box in boxes:
                    cls_id = int(box.cls[0].item())
                    conf = float(box.conf[0].item())
                    class_name = model.names.get(cls_id, str(cls_id))
                    x1, y1, x2, y2 = [float(v) for v in box.xyxy[0].tolist()]
                    output.append({
                        "className": class_name,
                        "confidence": conf,
                        "x1": x1,
                        "y1": y1,
                        "x2": x2,
                        "y2": y2,
                    })

        durations = self._timer.update(session_id, {item["className"] for item in output}, timestamp)
        for item in output:
            item["durationSec"] = durations[item["className"]]

        return output
