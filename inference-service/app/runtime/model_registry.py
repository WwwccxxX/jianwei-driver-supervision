import hashlib
import os
from pathlib import Path
from types import SimpleNamespace

from app.core.config import (
    BASE_DIR,
    DETECTION_GENERAL_WEIGHT_PATH,
    DETECTION_WEIGHT_PATH,
    EMOTION_WEIGHT_PATH,
)


# 在导入 Ultralytics 前指定可写目录，避免首次启动访问用户配置和下载模型。
for key, subdir in (("YOLO_CONFIG_DIR", "yolo"), ("MPLCONFIGDIR", "matplotlib")):
    directory = Path(os.environ.setdefault(key, str(BASE_DIR / "runtime-data" / subdir)))
    directory.mkdir(exist_ok=True, parents=True)
os.environ["YOLO_OFFLINE"] = "true"
os.environ["YOLO_AUTOINSTALL"] = "false"
os.environ["TORCH_FORCE_WEIGHTS_ONLY_LOAD"] = "1"


def _check_weight(path: Path, expected: str) -> None:
    with path.open("rb") as stream:
        digest = hashlib.file_digest(stream, "sha256").hexdigest()
    if digest != expected:
        raise RuntimeError(f"权重文件与项目随附版本不符，请核对 {path.name}")


for path in {DETECTION_WEIGHT_PATH, DETECTION_GENERAL_WEIGHT_PATH}:
    _check_weight(path, "fd4e7f5557e374b5bad0817ce88f04b6b148bc7d3d825bdd6a16c2750b71168f")
_check_weight(EMOTION_WEIGHT_PATH, "48115d042f9a88a77349e55819900ba094f91d97ac6ced46252f320159b781ef")

import torch
from torch import nn
from ultralytics.nn.modules import Bottleneck, C2f, Concat, Conv, Detect, DFL, SPPF
from ultralytics.nn.tasks import DetectionModel
from mediapipe.python import solution_base

from app.adapters.detection.yolo_detector import YoloDetectionAdapter
from app.adapters.emotion.emotion_adapter import EmotionRecognitionAdapter
from app.adapters.fatigue.fatigue_adapter import FatigueDetectionAdapter


if os.name == "nt" and not solution_base.__file__.isascii():
    # MediaPipe 0.10.21 的 C++ 图加载器在 Windows 下无法打开含中文的绝对路径。
    # 从服务目录启动后，资源位于 .venv 下。只调整该模块构造资源路径的方式，
    # 不改系统的 os.path，也不改虚拟环境中的第三方文件。
    if not os.path.relpath(solution_base.__file__).isascii():
        raise RuntimeError("请从 inference-service 目录启动，使用项目的 .venv。")
    solution_base.os = SimpleNamespace(
        sep=os.sep, path=SimpleNamespace(abspath=os.path.relpath, join=os.path.join)
    )


# best.pt 中还存有网络结构，仅在加载期间允许其使用已核对的库内模块。
with torch.serialization.safe_globals([
    DetectionModel, Conv, Concat, Bottleneck, C2f, DFL, SPPF, Detect,
    nn.SiLU, nn.BatchNorm2d, nn.ModuleList, nn.Sequential, nn.Conv2d,
    nn.Identity, nn.MaxPool2d, nn.Upsample,
]):
    yolo_detector = YoloDetectionAdapter()
emotion_recognizer = EmotionRecognitionAdapter()
fatigue_detector = FatigueDetectionAdapter()
