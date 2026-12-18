"""见微推理规则离线复核。
用法：python verify_rules.py <含 inference-service 的项目目录>
只读经 SHA-256 核对的函数，模型输出由测试替身提供。依赖 Python 3.10+、NumPy。
"""
import ast
from pathlib import Path
from zipfile import ZipFile
import sys, hashlib, platform, csv, json
from typing import Dict, List, Any
from collections import deque, OrderedDict
from threading import Lock
import time
from types import SimpleNamespace
import numpy as np

root = Path(__file__).resolve().parent
source = Path(sys.argv[1]) if len(sys.argv)>1 else root.parents[1]
engine_path = "adapters/fatigue/fatigue_engine.py"
historical_engine = "0faf55b819e59aac5838860023a7877cdcf463a3d13a69feb3a5d8244f411789"
current_engine = "4530ceddea397f04b7595ace64fdcc1cc601bf4f2565e14c5b023543d5d54cbb"
files = {
    engine_path: current_engine,
    "adapters/detection/yolo_detector.py": "ac258d82651fe4804a7163c9588c8901213048eb60c8af975e354db6bb268b1c",
    "core/rules.py": "896030de146735eda04f2169adf9073586ec951e42f8203a8bb610d337db09d1",
    "core/durations.py": "ee6b2a255e369752b33c8a64705bb4bc3c4e6bfbc061b1a59db66d84258f3a7a",
    "services/pipeline_service.py": "dd65d7db78024bb31fe7e642f94c15a864cf2602e11b763a4ea80b0f15e9c81c",
    "adapters/emotion/emotion_adapter.py": "b4473b1947d2e52e3380a383a4f845ba51c4fd10606a75a0b322a810ada4e4d4",
    "adapters/fatigue/fatigue_adapter.py": "68603df7f456f6b19a4c9536988325422fd9024bf9f1e167d593039a003a6b6b"
}
def parse_verified(filename):
    relative = "inference-service/app/" + filename
    if source.is_dir():
        data = (source / relative).read_bytes()
    else:
        with ZipFile(source) as archive:
            data = archive.read(next(f for f in archive.namelist() if not f.startswith("__MACOSX/") and (f==relative or f.endswith("/" + relative))))
    digest = hashlib.sha256(data).hexdigest()
    if filename == engine_path and digest == historical_engine:
        files[filename] = historical_engine
    if digest != files[filename]:
        raise ValueError(f"源码发生变动，请重新审查 {relative}")
    return ast.parse(data.decode("utf-8-sig"), filename=relative)
engine, target, rule, durations, pipeline, adapter, fatigue_adapter = map(parse_verified, files)
def body(tree):
    return next(node for node in tree.body if isinstance(node, ast.ClassDef)).body
def choose(nodes, *names):
    subset = [n for n in nodes if isinstance(n, ast.FunctionDef) and n.name in names]
    if len(subset) != len(names):
        raise ValueError("缺少函数")
    return subset
# 保留引擎构造函数中纯常数和队列的初始化，略去 35–42 行人脸模型加载。
e = choose(body(engine), "__init__", "calibration", "perclos_sliding_window", "process_eye_and_perclos", "process_yawn", "process_head_pose")
if files[engine_path] == current_engine:
    e.extend(choose(body(engine), "roll_difference"))
e[0].body = [s for s in e[0].body if 46 <= s.lineno <= 121]
e.extend(choose(rule.body, "evaluate_emotion_violation", "evaluate_distraction_violation", "evaluate_alcohol_violation"))
scope = dict(np=np, Dict=Dict, List=List, Any=Any, deque=deque)
exec(compile(ast.Module(body=e, type_ignores=[]), "checked_functions", "exec"), scope)
scope.update(OrderedDict=OrderedDict,Lock=Lock,time=time)
exec(compile(ast.Module(body=[n for n in durations.body if isinstance(n,ast.ClassDef)], type_ignores=[]),"durations","exec"),scope)
LabelTimer = scope["LabelTimer"]
class State:
    def log_message(self, msg):
        pass
for node in e:
    if not node.name.startswith('evaluate_'):
        setattr(State, node.name, scope[node.name])
distraction = scope["evaluate_distraction_violation"]
emotion = scope["evaluate_emotion_violation"]
def fresh():
    st = State()
    st.timer = LabelTimer(missing_ms=1000)
    return st

rows = []
def record(number, name, stim, expected, actual):
    rows.append([number, name, stim, expected, actual, "通过" if expected == actual else "未通过"])

# A 校准、闭眼和睁眼
for code, span, valid, expectation in [
    ("A01", 5, 15, [False, 15, 0, 0]),
    ("A02", 6, 14, [False, 14, 0, 0]),
    ("A03", 6, 15, [True, 15, 6, -2]),
]:
    st = fresh()
    st.calibration_start = 0
    for i in range(15):
        st.calibration(6, -2, True, i < valid, span*i/14)
    record(code, "姿态校准", f"15帧，{valid}帧有效，跨度{span}s，俯仰6°、横滚−2°",
           expectation, [st.calibrated, len(st.pitch_history), st.pitch_baseline, st.roll_baseline])
st = fresh()
def eye(st, ear, t):
    return st.process_eye_and_perclos(ear, t, [], "正常")[0]
eye(st, .20, 0)
eye(st, .19, 1)
record("A04", "闭眼界值", "t=0、1s时EAR分别为0.20、0.19", [False, True], [v for t,v in st.eye_state_history])
st = fresh()
eye(st, .19, 0)
levels = [eye(st, .19, t) for t in [1,1.01,2,2.01]]
record("A05", "闭眼持续时间", "起始EAR=0.19，连续闭眼1、1.01、2、2.01s", ["正常","预警","预警","疲劳"], levels)
st = fresh()
for t, val in enumerate([.19,.20,.26]):
    eye(st, val, t)
record("A06", "睁眼计数", "t=0、1、2s时EAR为0.19、0.20、0.26", [None,1], [st.eye_closed_start,len(st.blink_event_times)])

# P 预置 N−1 个样本，再向原眼部判定函数传入最后一个睁眼样本，隔离单次闭眼、眨眼计数。
st = fresh()
st.perclos_sliding_window(True, 0)
st.perclos_sliding_window(False, 60)
snap = [len(st.eye_state_history),st.current_perclos]
st.perclos_sliding_window(False, 60.01)
record("P01", "滑窗端点", "0s闭眼，60和60.01s睁眼", [2,50,2,0], snap+[len(st.eye_state_history),st.current_perclos])
for code,n,span,closed,pct,expect in [
    ("P02",16,60,6,37.5,"正常"),
    ("P03",30,19.99,10,33.3333,"正常"),
    ("P04",30,20,3,10,"正常"),
    ("P05",30,20,4,13.3333,"轻度疲劳"),
    ("P06",1000,60,219,21.9,"轻度疲劳"),
    ("P07",30,20,9,30,"疲劳"),
    ("P08",30,20,10,33.3333,"严重疲劳")]:
    st = fresh()
    for i in range(n-1):
        st.eye_state_history.append((span*i/(n-1),i<closed))
    level = eye(st,.3,span)
    record(code,"闭眼样本占比",f"{closed}/{n}帧闭眼，跨度{span}s，均匀采样，末帧睁眼",[pct,expect],[round(st.current_perclos,4),level])

# F 哈欠、眨眼与头部姿态
st = fresh()
for t,val in [(0,.6),(.5,.3),(1,.61),(1.05,.3)]:
    st.process_yawn(val,t,[],"正常")
record("F01","哈欠无效样本","MAR=0.60后回落，再以0.61维持0.05s后回落",0,len(st.yawn_event_times))
st = fresh()
levels = []
for i in range(6):
    st.process_yawn(.61,i,[],"正常")
    level = st.process_yawn(.59,i+.25,[],"正常")[0]
    if i+1 in (2,3,5,6):
        levels.append(level)
record("F02","哈欠次数","每秒1次，MAR=0.61维持0.25s后降至0.59，记录第2、3、5、6次",
    ["正常","轻度疲劳","轻度疲劳","严重疲劳"],levels)
st = fresh()
st.first_observation_time = 0
st.blink_event_times.extend([1,2,3,4])
record("F03","低眨眼频率","4次眨眼，观察29.99s和30s",["正常","轻度疲劳"],[eye(st,.3,t) for t in [29.99,30]])
st = fresh()
st.blink_event_times.extend(range(1,16))
l15 = eye(st,.3,15)
st.blink_event_times.append(16)
record("F04","高眨眼频率","窗口内15、16次眨眼",["正常","严重疲劳"],[l15,eye(st,.3,16)])
st = fresh()
levels = []
for i in range(3):
    st.process_head_pose(11,0,True,i,[],"正常")
    levels.append(st.process_head_pose(0,0,True,i+.6,[],"正常")[0])
record("F05","点头计数","俯仰角偏差11°，每次维持0.6s后回正，连续3次",["正常","正常","轻度疲劳"],levels)
levels = []
for t in [1,1.01]:
    st = fresh()
    st.process_head_pose(0,-13,True,0,[],"正常")
    levels.append(st.process_head_pose(0,0,True,t,[],"正常")[0])
record("F06","侧倾时长","横滚角偏差−13°，分别维持1、1.01s后回正",["正常","轻度疲劳"],levels)

# D 目标检测计时与分心规则
def duration(st,t,session="s",label="cup"):
    return st.timer.update(session,{label} if label else set(),round(t*1000)).get(label,0.0)
st = fresh()
lengths = [duration(st,t) for t in [0,2.99,3]]
record("D01","分心等级","同一会话0、2.99、3s均命中",["正常","轻度","严重"],[distraction([{"durationSec":d}])["level"] for d in lengths])
for code, gap, expected in [("D02",1,2),("D03",1.01,0)]:
    st = fresh()
    duration(st,0)
    duration(st,gap,label=None)
    record(code,"中断清零",f"0s命中，{gap}s空帧，2s再次命中",expected,duration(st,2))
st = fresh()
record("D04","会话隔离","A于0s、B于1s、A于4s命中",[0,0,4],[duration(st,t,s) for t,s in [(0,"A"),(1,"B"),(4,"A")]])
st = fresh()
record("D05","类别切换","同一会话0s为cup、4s为cell phone，无中间空帧",[0,0],[duration(st,0),duration(st,4,label="cell phone")])
record("D06","多目标时长","规则直接输入两项，持续时间分别0.5、3s","严重",distraction([{"durationSec":.5},{"durationSec":3}])["level"])

# E 独立情绪规则，持续时间由测试输入指定
for code,label,t,expected in [("E01","angry",2.99,"正常"),("E02","angry",3,"严重"),("E03","surprise",3,"轻度"),("E04","neutral",4,"正常")]:
    record(code,"情绪规则",f"{label}，{t}s",expected,emotion({"label":label,"durationSec":t})["level"])


# X 模型输出使用合成结果，执行实际类别计时、目标框处理、跨分支聚合和加载选择。
timer=LabelTimer(missing_ms=1000)
timer.update("A", {"cup"}, 0)
times=timer.update("A", {"cup","cell phone"}, 4000)
record("X01","多类别并存","0s有cup，4s同时有cup和cell phone",[4,0],[times["cup"],times["cell phone"]])
times=[timer.update("B",{"smoke"},t)["smoke"] for t in [0,8000,6000,9000,17001]]
record("X02","乱序与断流","同一目标依次在0、8、6、9、17.001s命中",[0,8,0,9,0],times)

class FakeYOLO:
    loaded=[]
    calls=[]
    def __init__(self,path):
        self.loaded.append(path)
        self.names={0:"smoke",1:"cup",2:"cell phone",3:"person"} if path!="empty.pt" else {3:"person"}
    def __call__(self,frame,verbose,classes,conf):
        self.calls.append(classes)
        return [SimpleNamespace(boxes=[SimpleNamespace(cls=np.array([n]),conf=np.array([p]),
                  xyxy=np.array([[1,2,3,4]])) for n,p in frame.boxes if n in classes and p>=conf])]

scope.update(YOLO=FakeYOLO,Path=Path,DETECTION_WEIGHT_PATH=Path("same.pt"),
    DETECTION_GENERAL_WEIGHT_PATH=Path("same.pt"),DETECTION_CONFIDENCE_THRESHOLD=.25,
    DISTRACTION_TARGET_NAMES={"smoke","cup","cell phone"},FrameInferRequest=SimpleNamespace)
exec(compile(ast.Module(body=[n for n in target.body if isinstance(n,ast.ClassDef)], type_ignores=[]),"detector","exec"),scope)
Adapter=scope["YoloDetectionAdapter"]
scope.update(yolo_detector=Adapter(),_emotion_timer=LabelTimer(),decode_base64_image=lambda frame: frame,
    emotion_recognizer=SimpleNamespace(predict=lambda f:dict(label=f.label,confidence=.8,preprocess={"faceCropApplied":f.face})),
    fatigue_detector=SimpleNamespace(predict=lambda f,**kw:dict(level="正常")))
exec(compile(ast.Module(body=choose(pipeline.body,"infer_from_frame"),type_ignores=[]),"pipeline","exec"),scope)

def simulate(session,t,label="neutral",face=True,boxes=()):
    payload = SimpleNamespace(sessionId=session,timestamp=round(t*1000),continuousDriveHours=0,
                             imageBase64=SimpleNamespace(label=label,face=face,boxes=boxes))
    result = scope["infer_from_frame"](payload)
    assert set(result) == {"detection","emotion","fatigue","violations"}
    assert [x["category"] for x in result["violations"]] == ["fatigue","alcohol","emotion","distraction"]
    return result

# 由眼部规则生成真实告警，再通过适配器与聚合函数得到对外事件。
from collections import defaultdict
scope.update(defaultdict=defaultdict, FatigueEngine=State)
exec(compile(ast.Module(body=[n for n in fatigue_adapter.body if isinstance(n,ast.ClassDef)],
                        type_ignores=[]),"fatigue_adapter","exec"),scope)
def fatigue_event(code, st, ear, t):
    level, alerts = st.process_eye_and_perclos(ear,t,[],"正常")
    st.infer = lambda frame, **kwargs: dict(fatigueLevel=level, alerts=alerts, perclos=st.current_perclos,
        eyeCloseDurationSec=(t-st.eye_closed_start if st.eye_closed_start is not None else 0))
    fixture = scope["FatigueDetectionAdapter"]()
    fixture._session_detectors[code] = st
    previous = scope["fatigue_detector"]
    try:
        scope["fatigue_detector"] = fixture
        item = simulate(code,t)["violations"][0]
    finally:
        scope["fatigue_detector"] = previous
    return [item[k] for k in ("type","label","level","status")]
for code, closed, blinks, expected in [
    ("F07",10,0,["perclos","PERCLOS过高","严重疲劳","严重疲劳"]),
    ("F08",3,16,["blink","眨眼频率异常","严重疲劳","严重疲劳"]),
    ("F10",4,16,["blink","眨眼频率异常","严重疲劳","严重疲劳"]),
]:
    st=fresh()
    st.eye_state_history.extend((20*i/29,i<closed) for i in range(29))
    st.blink_event_times.extend(range(-blinks,0))
    record(code,"疲劳事件归类",f"20s内{closed}/30帧闭眼，预置眨眼记录{blinks}次",expected,fatigue_event(code,st,.3,20))
st = fresh()
eye(st,.19,0)
record("F09","短窗口持续闭眼","0、2.01s连续闭眼，2帧闭眼占比100%",
       ["eyes_closed","闭眼时间过长","疲劳","疲劳"],fatigue_event("F09",st,.19,2.01))
rows.sort(key=lambda row: ("APFDEX".index(row[0][0]),row[0]))

def emotional(session,t,label,face=True):
    result=simulate(session,t,label,face)
    return [result["emotion"]["durationSec"],result["violations"][2]["level"]]
record("X03","表情计时","同一会话0、2.99、3s均为angry",[[0,"正常"],[2.99,"正常"],[3,"严重"]],
       [emotional("C",t,"angry") for t in [0,2.99,3]])
record("X04","表情切换和隔离","A在0s为angry，B在2s为angry，A在4、8s为surprise",[[0,"正常"],[0,"正常"],[0,"正常"],[4,"轻度"]],
       [emotional("A",0,"angry"),emotional("B",2,"angry"),emotional("A",4,"surprise"),emotional("A",8,"surprise")])
record("X05","人脸缺失","0、2、4s为angry，第2次未检出人脸",[[0,"正常"]]*3,
       [emotional("D",t,"angry",t!=2) for t in [0,2,4]])

def main_target(result):
    item=result["violations"][3]
    return [item[k] for k in ("type","label","confidence","level")]
simulate("E",0,boxes=[(0,.7)])
record("X06","主目标对应","smoke持续4s，置信度0.7，cup首次出现，置信度0.9",["smoke","smoke",.7,"严重"],
       main_target(simulate("E",4,boxes=[(0,.7),(1,.9)])))
simulate("F",0,boxes=[(1,.7),(2,.9)])
record("X07","同长择优","cup与cell phone均持续2s，置信度分别0.7、0.9",["cell phone","cell phone",.9,"轻度"],
       main_target(simulate("F",2,boxes=[(1,.7),(2,.9)])))
FakeYOLO.loaded.clear()
FakeYOLO.calls.clear()
ad=Adapter()
ad.predict(SimpleNamespace(boxes=[]),"test",0)
record("X08","相同路径复用","两路配置为同一路径，记录实例数、调用数及传入类别",[1,1,[[0,1,2]]],
       [len(FakeYOLO.loaded),len(FakeYOLO.calls),FakeYOLO.calls.copy()])
FakeYOLO.loaded.clear()
FakeYOLO.calls.clear()
scope["DETECTION_GENERAL_WEIGHT_PATH"]=Path("empty.pt")
ad=Adapter()
ad.predict(SimpleNamespace(boxes=[]),"test",0)
record("X09","空类别跳过","两路路径不同，第二路无可用类别，记录实例数、调用数和传入类别",[2,1,[[0]]],
       [len(FakeYOLO.loaded),len(FakeYOLO.calls),FakeYOLO.calls.copy()])

class FakeModel:
    def __init__(self,kind):
        self.kind=kind
    def load_state_dict(self,weights,strict):
        if not strict or any(k.startswith("module.") for k in weights):
            raise AssertionError("权重严格校验或前缀处理错误")
def mock_load(path,map_location,weights_only):
    if not weights_only: raise AssertionError("需限制为仅加载权重")
    return [{"state_dict":{"module.fc.weight":1}},{"model_state_dict":{"cls_head.3.weight":1}},{"unknown":1}][path]
scope.update(torch=SimpleNamespace(load=mock_load),efficient_face=lambda:FakeModel("基础版"),
    efficientface_vit_cbam=lambda **kw:FakeModel("组合版"),EMOTION_LABELS=tuple(range(7)))
exec(compile(ast.Module(body=choose(body(adapter),"_load_checkpoint"),type_ignores=[]),"loader","exec"),scope)
kinds=[]
for index in range(3):
    try:
        kinds.append(scope["_load_checkpoint"](SimpleNamespace(checkpoint_path=index,device="cpu")).kind)
    except ValueError:
        kinds.append("拒绝")
record("X10","权重分支","构造基础版、组合版和未知分类头的键名，检查严格加载",["基础版","组合版","拒绝"],kinds)


# 单独存放每次复跑结果，保留论文所用的原始 CSV 和环境摘要。
output = root / ("recheck" if files[engine_path] == current_engine else "recheck-legacy")
output.mkdir(exist_ok=True)
with (output/"results.csv").open("w",encoding="utf-8-sig",newline="") as fh:
    writer = csv.writer(fh)
    writer.writerow(["编号","项目","输入","预期","实测","结论"])
    writer.writerows(rows)
summary={"python":platform.python_version(),"numpy":np.__version__,"platform":[platform.system(),platform.version(),platform.machine()],"sha256":files,"passed":sum(r[-1]=="通过" for r in rows),"total":len(rows)}
(output/"summary.json").write_text(json.dumps(summary,ensure_ascii=False,indent=2),encoding="utf-8")
for row in rows:
    print(*row)
print(summary)
if summary["passed"]!=summary["total"]:
    raise SystemExit(1)
