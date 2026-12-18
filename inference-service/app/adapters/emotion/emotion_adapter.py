from typing import Any, Dict, Tuple

import cv2
import mediapipe as mp
import numpy as np
import torch

from app.adapters.emotion.EfficientFace import efficient_face
from app.adapters.emotion.efficientface_vit_cbam import efficientface_vit_cbam
from app.core.config import (
    EMOTION_IMAGE_SIZE,
    EMOTION_LABELS,
    EMOTION_NORMALIZE_MEAN,
    EMOTION_NORMALIZE_STD,
    EMOTION_WEIGHT_PATH,
)


class EmotionRecognitionAdapter:
    def __init__(self, checkpoint_path=EMOTION_WEIGHT_PATH):
        self.checkpoint_path = str(checkpoint_path)
        self.device = torch.device("cpu")
        self.mean = torch.tensor(EMOTION_NORMALIZE_MEAN, dtype=torch.float32).view(1, 3, 1, 1)
        self.std = torch.tensor(EMOTION_NORMALIZE_STD, dtype=torch.float32).view(1, 3, 1, 1)
        self.model = self._load_checkpoint().to(self.device).eval()
        self.mp_face_detection = mp.solutions.face_detection
        self.face_detector = self.mp_face_detection.FaceDetection(model_selection=0, min_detection_confidence=0.5)

    def _load_checkpoint(self):
        checkpoint = torch.load(self.checkpoint_path, map_location=self.device, weights_only=True)
        state = checkpoint.get("state_dict", checkpoint.get("model_state_dict", checkpoint))
        weights = {k.removeprefix("module."): v for k, v in state.items()}
        # 两套训练权重的分类层命名不同，禁止用随机初始化的层静默替代。
        if "fc.weight" in weights:
            model = efficient_face()
        elif "cls_head.3.weight" in weights:
            model = efficientface_vit_cbam(num_classes=len(EMOTION_LABELS))
        else:
            raise ValueError("无法识别情绪模型的分类层")
        model.load_state_dict(weights, strict=True)
        return model

    def _extract_face_crop(self, frame: np.ndarray) -> Tuple[np.ndarray, Dict[str, Any]]:
        h, w = frame.shape[:2]
        rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        result = self.face_detector.process(rgb)
        if not result.detections:
            return frame, {
                "faceCropApplied": False,
                "faceBox": None,
                "faceDetectionConfidence": 0.0,
            }

        detection = max(result.detections, key=lambda item: item.score[0] if item.score else 0.0)
        score = float(detection.score[0]) if detection.score else 0.0
        box = detection.location_data.relative_bounding_box
        x1 = max(int(box.xmin * w), 0)
        y1 = max(int(box.ymin * h), 0)
        x2 = min(int((box.xmin + box.width) * w), w)
        y2 = min(int((box.ymin + box.height) * h), h)

        box_w = max(x2 - x1, 1)
        box_h = max(y2 - y1, 1)
        pad_x = int(box_w * 0.18)
        pad_y = int(box_h * 0.22)

        crop_x1 = max(x1 - pad_x, 0)
        crop_y1 = max(y1 - pad_y, 0)
        crop_x2 = min(x2 + pad_x, w)
        crop_y2 = min(y2 + pad_y, h)

        cropped = frame[crop_y1:crop_y2, crop_x1:crop_x2]
        if cropped.size == 0:
            return frame, {
                "faceCropApplied": False,
                "faceBox": None,
                "faceDetectionConfidence": score,
            }

        return cropped, {
            "faceCropApplied": True,
            "faceBox": {
                "x1": crop_x1,
                "y1": crop_y1,
                "x2": crop_x2,
                "y2": crop_y2,
                "width": crop_x2 - crop_x1,
                "height": crop_y2 - crop_y1,
            },
            "faceDetectionConfidence": score,
        }

    def _preprocess(self, frame: np.ndarray) -> Tuple[torch.Tensor, Dict[str, Any]]:
        cropped, crop_meta = self._extract_face_crop(frame)
        rgb = cv2.cvtColor(cropped, cv2.COLOR_BGR2RGB)
        resized = cv2.resize(rgb, (EMOTION_IMAGE_SIZE, EMOTION_IMAGE_SIZE), interpolation=cv2.INTER_LINEAR)
        tensor = torch.from_numpy(resized).float() / 255.0
        tensor = tensor.permute(2, 0, 1).unsqueeze(0)
        tensor = (tensor - self.mean) / self.std
        return tensor.to(self.device), crop_meta

    def predict(self, frame, duration_sec: float = 0.0, label_order_confirmed: bool = False) -> Dict[str, Any]:
        tensor, crop_meta = self._preprocess(frame)
        with torch.no_grad():
            logits = self.model(tensor)
            probs = torch.softmax(logits, dim=1)[0]
        best_idx = int(torch.argmax(probs).item())
        scores = {label: float(probs[idx].item()) for idx, label in enumerate(EMOTION_LABELS)}
        return {
            "category": "emotion",
            "type": EMOTION_LABELS[best_idx],
            "label": EMOTION_LABELS[best_idx],
            "labelIndex": best_idx,
            "confidence": float(probs[best_idx].item()),
            "scores": scores,
            "durationSec": float(duration_sec),
            "preprocess": {
                "colorSpace": "RGB",
                "imageSize": EMOTION_IMAGE_SIZE,
                "normalized": True,
                "mean": list(EMOTION_NORMALIZE_MEAN),
                "std": list(EMOTION_NORMALIZE_STD),
                "faceCropApplied": crop_meta["faceCropApplied"],
                "faceBox": crop_meta["faceBox"],
                "faceDetectionConfidence": crop_meta["faceDetectionConfidence"],
                "labelOrderConfirmedFromTraining": label_order_confirmed,
            },
        }
