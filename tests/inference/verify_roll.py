"""独立验证横滚角的跨界校准、带符号角差和侧倾时长。只依赖 NumPy。"""
import ast
import csv
import hashlib
from collections import deque
from pathlib import Path
import sys

import numpy as np


root = Path(__file__).resolve().parent
project = Path(sys.argv[1]) if len(sys.argv) > 1 else root.parents[1]
path = project / "inference-service/app/adapters/fatigue/fatigue_engine.py"
source = path.read_bytes()
if hashlib.sha256(source).hexdigest() != "4530ceddea397f04b7595ace64fdcc1cc601bf4f2565e14c5b023543d5d54cbb":
    raise ValueError("请先核对疲劳引擎版本。")

# 仅保留经核对的方法和构造函数内的常数、初始状态，跳过 FaceMesh 的实例化。
engine = next(node for node in ast.parse(source).body
              if isinstance(node, ast.ClassDef) and node.name == "FatigueEngine")
names = {"__init__", "calibration", "roll_difference", "process_head_pose"}
engine.body = [node for node in engine.body if isinstance(node, ast.FunctionDef) and node.name in names]
init = next(node for node in engine.body if node.name == "__init__")
init.body = [node for node in init.body if 46 <= node.lineno <= 121]
scope = {"np": np, "deque": deque}
exec(compile(ast.Module(body=[engine], type_ignores=[]), str(path), "exec"), scope)
State = scope["FatigueEngine"]
State.log_message = lambda self, msg: None
cases = []


def record(number, case, expected, actual):
    cases.append([number, case, expected, actual, "通过" if expected == actual else "未通过"])


def calibrated(rolls):
    state = State()
    state.calibration_start = 0
    for i, roll in enumerate(rolls):
        state.calibration(0, roll, True, True, 0.4 * i)
    if not state.calibrated:
        raise ValueError("未完成姿态校准。")
    return state


def tilt(roll, duration):
    state = calibrated([179] * 15)
    state.process_head_pose(0, roll, True, 0, [], "正常")
    level, _ = state.process_head_pose(0, 179, True, duration, [], "正常")
    return level


record("R01", "179° 到 −179° 的有符号角差", 2, calibrated([179] * 15).roll_difference(-179))
record("R02", "−179° 到 179° 的有符号角差", -2, calibrated([-179] * 15).roll_difference(179))
record("R03", "校准前 14 帧交替为 ±179°，第 15 帧为 180°", -180,
       calibrated([179, -179] * 7 + [180]).roll_baseline)
record("R04", "基准 179°，−169° 持续 1.5 秒后回正，角差恰为 12°", "正常", tilt(-169, 1.5))
record("R05", "基准 179°，−168° 持续 1 秒后回正", "正常", tilt(-168, 1))
record("R06", "基准 179°，−168° 持续 1.01 秒后回正", "轻度疲劳", tilt(-168, 1.01))
record("R07", "基准 179°，−179° 持续 1.5 秒后回正", "正常", tilt(-179, 1.5))

with (root / "roll-http.csv").open(encoding="utf-8-sig", newline="") as fh:
    frames = list(csv.DictReader(fh))
state = calibrated([float(row["roll_deg"]) for row in frames[:15]])
diffs = [state.roll_difference(float(row["roll_deg"])) for row in frames[15:]]
record("R08", "复算 33 帧实测样本的基准、校准后最大绝对角差和逐帧角差",
       [-179.39, 19.44, True],
       [round(state.roll_baseline, 2), round(max(map(abs, diffs)), 2),
        len(frames) == 33 and all(abs(d - float(row["diff_after_deg"])) < 1e-8
                                  for d, row in zip(diffs, frames[15:]))])
out = root / "recheck"
out.mkdir(exist_ok=True)
with (out / "roll-results.csv").open("w", encoding="utf-8-sig", newline="") as fh:
    writer = csv.writer(fh)
    writer.writerow(["编号", "输入", "预期", "实测", "结论"])
    writer.writerows(cases)
passed = sum(case[-1] == "通过" for case in cases)
print(f"Roll tests: {passed}/{len(cases)}")
if passed != len(cases):
    raise SystemExit(1)
