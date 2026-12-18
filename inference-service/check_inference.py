"""在启动推理服务后，用虚拟环境随附的公开样图检查三路接口。"""
import argparse
import base64
import io
import json
import time
from importlib.metadata import distribution
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener
from uuid import uuid4

from PIL import Image


class LocalOnly(HTTPRedirectHandler):
    def redirect_request(self, *args):
        return None


def check(condition, message):
    if not condition:
        raise RuntimeError(message)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=8000)
    port = parser.parse_args().port
    base = f"http://127.0.0.1:{port}"
    client = build_opener(ProxyHandler({}), LocalOnly())
    with client.open(base + "/health", timeout=5) as response:
        health = json.load(response)
        check(health.get("success") and health.get("message") == "inference-service is running",
              "请核对端口和推理服务。")

    def send(image, session, timestamp):
        payload = {"sessionId": session, "timestamp": timestamp,
                   "imageBase64": base64.b64encode(image).decode("ascii")}
        request = Request(base + "/infer/frame", json.dumps(payload).encode(),
                          {"Content-Type": "application/json"})
        with client.open(request, timeout=60) as response:
            result = json.load(response)
        check(result.get("success"), "推理失败。")
        data = result["data"]
        objects, emotion, fatigue = data["detection"], data["emotion"], data["fatigue"]
        check(isinstance(objects, list), "缺少目标检测结果。")
        check(len(emotion["scores"]) == 7 and abs(sum(emotion["scores"].values()) - 1) < 1e-5,
              "七类表情概率异常。")
        check(fatigue["sessionId"] == session, "会话标识不匹配。")
        metrics = fatigue["metrics"]
        print(f"目标 {len(objects)} 个，表情 {emotion['label']}，持续 {emotion['durationSec']} 秒，"
              f"人脸 {metrics['faceDetected']}，第 {metrics['observedFrameCount']} 帧")
        return emotion, metrics

    blank = io.BytesIO()
    Image.new("RGB", (320, 240), "gray").save(blank, "JPEG")
    face = distribution("matplotlib").locate_file(
        "matplotlib/mpl-data/sample_data/grace_hopper.jpg"
    ).read_bytes()
    session = "check-" + uuid4().hex
    start = time.time_ns() // 1_000_000
    emotion, metrics = send(blank.getvalue(), session + "-blank", start)
    check(not emotion["preprocess"]["faceCropApplied"] and not metrics["faceDetected"],
          "空白帧上的人脸判定异常。")
    for i in range(3):
        emotion, metrics = send(face, session, start + 1500 * i)
        check(emotion["preprocess"]["faceCropApplied"] and metrics["faceDetected"],
              "请检查 MediaPipe 人脸检测和关键点模型。")
        check(emotion["durationSec"] == 1.5 * i and metrics["observedFrameCount"] == i + 1,
              "相同图像的连续计时或观察帧数异常。")
    emotion, metrics = send(face, session + "-new", start + 4500)
    check(emotion["durationSec"] == 0 and metrics["observedFrameCount"] == 1,
          "请检查会话隔离。")
    print("五帧接口检查通过。目标框数仅供核对模型输出，不能用于判断准确率。")


if __name__ == "__main__":
    main()
