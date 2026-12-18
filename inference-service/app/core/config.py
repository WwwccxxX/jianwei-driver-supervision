from pathlib import Path

BASE_DIR = Path(__file__).resolve().parents[2]
APP_DIR = BASE_DIR / "app"
ASSETS_DIR = BASE_DIR / "assets"
WEIGHTS_DIR = ASSETS_DIR / "weights"

DETECTION_WEIGHT_PATH = WEIGHTS_DIR / "detection" / "best.pt"
DETECTION_GENERAL_WEIGHT_PATH = WEIGHTS_DIR / "detection" / "best.pt"
EMOTION_WEIGHT_PATH = WEIGHTS_DIR / "emotion" / "EfficientFace_Trained_on_RAFDB.pth.tar"

DEFAULT_DEVICE = "cpu"
DETECTION_CONFIDENCE_THRESHOLD = 0.25
DISTRACTION_TARGET_NAMES = {
    "cup",
    "wine glass",
    "cell phone",
    "bottle",
    "apple",
    "book",
    "hair drier",
    "scissors",
    "smoke",
}
EMOTION_IMAGE_SIZE = 224
EMOTION_NORMALIZE_MEAN = (0.57535914, 0.44928582, 0.40079932)
EMOTION_NORMALIZE_STD = (0.20735591, 0.18981615, 0.18132027)
EMOTION_LABELS = (
    "neutral",
    "happy",
    "sad",
    "surprise",
    "fear",
    "disgust",
    "angry",
)
