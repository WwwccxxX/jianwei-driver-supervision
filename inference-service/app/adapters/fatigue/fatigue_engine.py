import cv2
import mediapipe as mp
import numpy as np
import time
from collections import deque
from scipy.spatial import distance as dist


# ==================== 疲劳检测器类 ====================
class FatigueEngine:
    """
    疲劳检测器类

    功能：
        实时检测驾驶员的疲劳状态，基于以下指标：
        - 眼睛闭合时间（单次闭眼超过1秒预警，2秒疲劳）
        - 眨眼频率（正常5-15次/分钟，低于5疲劳初期，高于15严重疲劳）
        - PERCLOS（闭眼时间比例，>10%预警，>21.9%疲劳，>30%重度疲劳）
        - 打哈欠频率（>2次/分钟疲劳，>5次/分钟重度疲劳）
        - 头部姿态：点头（Pitch偏差>10°且>0.5秒）、前倾（偏差>15°且>1秒）、侧倾（Roll偏差绝对值>12°且>1秒）
        - 点头频率（1分钟内≥3次疲劳）

    使用流程：
        1. 创建实例：detector = FatigueDetector()
        2. 循环读取摄像头帧，调用 process_frame() 处理每一帧
        3. 处理后的帧已绘制指标和警告，直接显示即可
        4. 按 q 键退出

    内部状态会在初始化时自动重置，校准超过5秒且至少有15帧有效姿态后建立基准。
    """

    def __init__(self):
        """初始化疲劳检测器，设置所有参数和状态变量"""
        # 初始化MediaPipe
        self.mp_face_mesh = mp.solutions.face_mesh
        self.face_mesh = self.mp_face_mesh.FaceMesh(
            static_image_mode=False,
            max_num_faces=1,
            refine_landmarks=True,
            min_detection_confidence=0.5,
            min_tracking_confidence=0.5
        )

        # ---------- 可调节参数 ----------
        # 眼睛闭合参数
        self.EYE_AR_THRESH = 0.20  # EAR阈值，低于此值判定为闭眼
        self.CLOSE_EYE_DANGER_SEC = 2.0  # 单次闭眼超过此秒数判定为疲劳
        self.CLOSE_EYE_WARN_SEC = 1.0  # 单次闭眼超过此秒数判定为预警

        # 眨眼频率参数（次/分钟）
        self.BLINK_FREQ_FATIGUE_MIN = 5  # 眨眼频率低于此值判定疲劳初期
        self.BLINK_FREQ_SEVERE_MAX = 15  # 眨眼频率高于此值判定严重疲劳

        # PERCLOS参数（%）
        # 注意：PERCLOS 标准通常要求统计过去1分钟内的闭眼时间比例
        self.PERCLOS_WINDOW_SEC = 60.0  # 统计窗口长度（秒），即计算过去60秒内的PERCLOS
        self.BLINK_LOW_FREQ_DELAY_SEC = 30.0  # 低眨眼频率延迟生效时间，避免观察窗口过短误判
        self.PERCLOS_WARN_MIN = 10.0  # 预警阈值 (%)
        self.PERCLOS_FATIGUE_MIN = 21.9  # 疲劳阈值 (%)
        self.PERCLOS_SEVERE_MIN = 30.0  # 重度疲劳阈值 (%)

        # 打哈欠参数
        self.MAR_THRESH = 0.60  # MAR阈值，高于此值判定张嘴（打哈欠）
        self.YAWN_FREQ_FATIGUE_MIN = 2  # 打哈欠频率高于此值判定疲劳
        self.YAWN_FREQ_SEVERE_MIN = 5  # 打哈欠频率高于此值判定重度疲劳

        # 头部姿态参数（角度偏差）
        self.HEAD_PITCH_NOD_THRESH = 10.0  # Pitch偏差超过此值视为点头
        self.HEAD_PITCH_NOD_DUR_SEC = 0.5  # 点头持续超过此秒数才计数
        self.HEAD_PITCH_LEAN_THRESH = 15.0  # Pitch偏差超过此值视为前倾
        self.HEAD_PITCH_LEAN_DUR_SEC = 1.0  # 前倾持续超过此秒数触发警告
        self.HEAD_ROLL_TILT_THRESH = 12.0  # Roll偏差绝对值超过此值视为侧倾
        self.HEAD_ROLL_TILT_DUR_SEC = 1  # 侧倾持续超过此秒数触发警告
        self.NOD_PER_MINUTE_WARN = 3  # 1分钟内点头次数达到此值触发疲劳

        # 时间窗口参数（秒）
        self.CALIBRATION_SEC = 5.0  # 头部姿态校准期长度
        self.YAWN_WINDOW_SEC = 60.0  # 打哈欠频率统计窗口
        self.NOD_WINDOW_SEC = 60.0  # 点头频率统计窗口（也用于前倾、侧倾）

        # ---------- 状态变量（不要手动修改） ----------
        # 校准
        self.calibrated = False  # 是否已完成校准
        self.calibration_start = None  # 校准开始时间戳
        self.pitch_baseline = 0.0  # Pitch基准值（正常姿态）
        self.roll_baseline = 0.0  # Roll基准值
        self.pitch_history = []  # 校准期内Pitch历史值列表
        self.roll_history = []  # 校准期内Roll历史值列表

        # 眼睛与 PERCLOS（使用滑动窗口存储每帧的闭眼状态）
        self.eye_closed_start = None  # 当前闭眼开始时间戳
        self.blink_event_times = deque()  # 存储每次眨眼的时间戳（滑动窗口）
        # PERCLOS 滑动窗口：存储 (时间戳, is_closed) 对，队列长度自动保持为过去60秒内的所有帧
        self.eye_state_history = deque()  # 用于 PERCLOS 滑动窗口
        self.current_perclos = 0.0  # 当前 PERCLOS 值（实时更新）

        # 打哈欠
        self.yawn_event_times = deque()  # 存储每次打哈欠的时间戳
        self.is_yawn_active = False  # 当前是否正在打哈欠中
        self.yawn_start_time = None  # 当前哈欠开始时间戳

        # 头部姿态事件（新增前倾、侧倾的事件记录）
        self.nod_event_times = deque()  # 点头事件时间戳
        self.lean_event_times = deque()  # 前倾事件时间戳（满足持续时间的前倾）
        self.tilt_event_times = deque()  # 侧倾事件时间戳
        self.is_nodding = False  # 当前是否正在点头中
        self.nod_start_time = None  # 当前点头开始时间戳
        self.is_leaning = False  # 当前是否正在前倾中
        self.lean_start_time = None  # 当前前倾开始时间戳
        self.is_tilting = False  # 当前是否正在侧倾中
        self.tilt_start_time = None  # 当前侧倾开始时间戳

        # 日志开关
        self.enable_terminal_log = True  # 是否在终端打印警告
        self.MIN_CALIBRATION_FRAMES = 15
        self.MIN_OBSERVATION_FRAMES = 12
        self.MIN_OBSERVATION_SEC = 3.0
        self.MIN_FACE_WINDOW_FRAMES = 6
        self.MIN_FACE_WINDOW_SEC = 1.0
        self.first_observation_time = None
        self.observed_frame_count = 0

    def reset_calibration(self):
        """
        重置校准状态

        功能：
            清除已建立的头部姿态基准，重新开始30秒校准期。
            通常在用户改变坐姿或摄像头位置后调用。

        使用示例：
            detector.reset_calibration()
        """
        self.calibrated = False
        self.calibration_start = time.time()
        self.pitch_history.clear()
        self.roll_history.clear()
        self.first_observation_time = None
        self.observed_frame_count = 0
        print("校准已重置，重新开始校准...")

    def log_message(self, msg):
        """
        带时间戳的终端打印

        功能：
            在控制台输出带时间信息的日志，用于调试和记录。

        参数：
            msg: str，要打印的消息

        使用示例：
            detector.log_message("检测到疲劳")
        """
        if self.enable_terminal_log:
            timestamp = time.strftime("%Y-%m-%d %H:%M:%S")
            print(f"[{timestamp}] {msg}")

    # ---------- 几何计算函数（静态方法） ----------
    @staticmethod
    def eye_aspect_ratio(eye_points):
        """
        计算眼睛纵横比 (EAR, Eye Aspect Ratio)

        功能：
            根据6个眼睛关键点计算EAR值，用于判断眼睛闭合程度。
            公式：EAR = (||p2-p6|| + ||p3-p5||) / (2 * ||p1-p4||)
            正常睁眼时 EAR ≈ 0.25~0.35，闭眼时 EAR < 0.20

        参数：
            eye_points: list of tuples，6个点坐标，顺序：
                        [外眼角, 上内侧, 上外侧, 内眼角, 下内侧, 下外侧]

        返回：
            float，EAR值，如果点数不足6个则返回0.0

        使用示例：
            ear = FatigueDetector.eye_aspect_ratio(left_eye_pts)
        """
        if len(eye_points) < 6:
            return 0.0
        A = dist.euclidean(eye_points[1], eye_points[5])
        B = dist.euclidean(eye_points[2], eye_points[4])
        C = dist.euclidean(eye_points[0], eye_points[3])
        if C == 0:
            return 0.0
        ear = (A + B) / (2.0 * C)
        return ear

    @staticmethod
    def mouth_aspect_ratio(mouth_points):
        """
        计算嘴巴纵横比 (MAR, Mouth Aspect Ratio)

        功能：
            根据4个嘴巴关键点计算MAR值，用于判断嘴巴张开程度（打哈欠）。
            公式：MAR = 垂直距离(上下唇中点) / 水平距离(左右嘴角)
            正常闭嘴时 MAR < 0.5，打哈欠时 MAR > 0.6~0.7

        参数：
            mouth_points: list of tuples，4个点坐标，顺序：
                          [上唇中点, 下唇中点, 左嘴角, 右嘴角]

        返回：
            float，MAR值，如果点数不足4个或水平距离为0则返回0.0

        使用示例：
            mar = FatigueDetector.mouth_aspect_ratio(mouth_pts)
        """
        if len(mouth_points) < 4:
            return 0.0
        vertical = dist.euclidean(mouth_points[0], mouth_points[1])
        horizontal = dist.euclidean(mouth_points[2], mouth_points[3])
        if horizontal == 0:
            return 0.0
        mar = vertical / horizontal
        return mar

    @staticmethod
    def rotation_matrix_to_euler_angles(R):
        """
        将旋转矩阵转换为欧拉角（Pitch, Yaw, Roll）

        功能：
            从 solvePnP 得到的旋转矩阵中解算出头部的俯仰角、偏航角和滚转角。

        参数：
            R: numpy.ndarray，3x3 旋转矩阵

        返回：
            tuple (pitch, yaw, roll)，单位：度（°）

        使用示例：
            pitch, yaw, roll = FatigueDetector.rotation_matrix_to_euler_angles(rot_mat)
        """
        sy = np.sqrt(R[0, 0] ** 2 + R[1, 0] ** 2)
        singular = sy < 1e-6
        if not singular:
            pitch = np.arctan2(-R[2, 0], sy)
            yaw = np.arctan2(R[1, 0], R[0, 0])
            roll = np.arctan2(R[2, 1], R[2, 2])
        else:
            pitch = np.arctan2(-R[2, 0], sy)
            yaw = np.arctan2(-R[1, 2], R[1, 1])
            roll = 0
        return np.degrees(pitch), np.degrees(yaw), np.degrees(roll)

    @staticmethod
    def get_camera_matrix(frame_width, frame_height):
        """
        估算相机内参矩阵

        功能：
            根据图像尺寸估算相机内参，用于 solvePnP。
            假设主点(cx,cy)为图像中心，焦距 fx=fy=图像宽度（常见近似）。

        参数：
            frame_width: int，图像宽度（像素）
            frame_height: int，图像高度（像素）

        返回：
            numpy.ndarray，3x3 相机内参矩阵

        使用示例：
            camera_matrix = FatigueDetector.get_camera_matrix(640, 480)
        """
        c_x, c_y = frame_width / 2, frame_height / 2
        f_x, f_y = frame_width, frame_width
        return np.array([[f_x, 0, c_x],
                         [0, f_y, c_y],
                         [0, 0, 1]], dtype=np.float64)

    def get_head_pose(self, landmarks, w, h):
        """
        计算头部姿态欧拉角

        功能：
            利用 MediaPipe 的人脸关键点和标准3D模型，通过 solvePnP 解算头部旋转角度。

        参数：
            landmarks: MediaPipe 人脸关键点对象（包含468个点）
            w: int，图像宽度
            h: int，图像高度

        返回：
            tuple (pitch, yaw, roll, success)
            - pitch: float，俯仰角（度）
            - yaw: float，偏航角（度）
            - roll: float，滚转角（度）
            - success: bool，计算是否成功

        使用示例：
            pitch, yaw, roll, ok = detector.get_head_pose(landmarks, w, h)
            if ok:
                print(f"Pitch={pitch:.1f}")
        """
        # 3D模型点（世界坐标，单位：毫米）
        model_points_3d = np.array([
            (0.0, 0.0, 0.0),  # 鼻尖
            (0.0, -330.0, -65.0),  # 下巴
            (-225.0, 170.0, -135.0),  # 左眼角
            (225.0, 170.0, -135.0),  # 右眼角
            (-150.0, -150.0, -125.0),  # 左上嘴角
            (150.0, -150.0, -125.0)  # 右上嘴角
        ], dtype=np.float64)
        model_points_idx = [1, 199, 33, 263, 61, 291]

        image_points = []
        for idx in model_points_idx:
            if idx >= len(landmarks.landmark):
                return 0.0, 0.0, 0.0, False
            x = int(landmarks.landmark[idx].x * w)
            y = int(landmarks.landmark[idx].y * h)
            image_points.append((x, y))

        if len(image_points) < 4:
            return 0.0, 0.0, 0.0, False

        image_points = np.array(image_points, dtype=np.float64)
        camera_matrix = self.get_camera_matrix(w, h)
        dist_coeffs = np.zeros((4, 1), dtype=np.float64)

        try:
            success, rot_vec, trans_vec = cv2.solvePnP(
                model_points_3d, image_points, camera_matrix, dist_coeffs,
                flags=cv2.SOLVEPNP_ITERATIVE
            )
            if success:
                rot_mat, _ = cv2.Rodrigues(rot_vec)
                pitch, yaw, roll = self.rotation_matrix_to_euler_angles(rot_mat)
                return pitch, yaw, roll, True
        except cv2.error:
            pass
        return 0.0, 0.0, 0.0, False

    # ---------- 校准 ----------
    def calibration(self, pitch, roll, face_detected, head_pose_valid, current_time):
        """
        更新头部姿态校准

        功能：
            在校准期内收集 Pitch 和 Roll 数据，校准期结束后计算基准值。
            如果校准期内有效数据不足15帧，自动延长校准期。

        参数：
            pitch: float，当前帧的俯仰角
            roll: float，当前帧的滚转角
            face_detected: bool，是否检测到人脸
            head_pose_valid: bool，头部姿态计算是否有效
            current_time: float，当前时间戳（秒）

        无返回值，直接修改 self.calibrated, self.pitch_baseline 等状态。

        使用示例：
            detector.calibration(pitch, roll, face_detected, head_pose_valid, time.time())
        """
        if not self.calibrated:
            if face_detected and head_pose_valid:
                self.pitch_history.append(pitch)
                self.roll_history.append(roll)
            if (current_time - self.calibration_start) > self.CALIBRATION_SEC and len(self.pitch_history) >= self.MIN_CALIBRATION_FRAMES:
                self.pitch_baseline = float(np.mean(self.pitch_history))
                # 连续帧的 179°、−179° 仅相差 2°。展开跳变后再求均值，
                # 将基准统一放回 [−180°, 180°)，避免正负角度互相抵消。
                mean_roll = np.mean(np.unwrap(self.roll_history, period=360.0))
                self.roll_baseline = float((mean_roll + 180.0) % 360.0 - 180.0)
                self.calibrated = True
                self.first_observation_time = current_time
                self.observed_frame_count = 0
                self.log_message(
                    f"校准完成：Pitch基准={self.pitch_baseline:.2f}°, Roll基准={self.roll_baseline:.2f}°")

    # ---------- 眼睛与 PERCLOS（滑动窗口实现）----------
    def perclos_sliding_window(self, is_closed, current_time):
        """
        使用滑动窗口更新 PERCLOS 值

        功能：
            将当前帧的闭眼状态和时间戳存入队列，清理超过60秒的旧数据，
            然后计算过去60秒内闭眼帧数占总帧数的百分比，存入 self.current_perclos。

        参数：
            is_closed: bool，当前帧是否闭眼（True/False）
            current_time: float，当前时间戳

        无返回值，直接更新 self.current_perclos 和 self.eye_state_history

        注意：
            本方法不再需要 total_frames 和 closed_frames 累加器，因为所有帧信息都存储在队列中。
        """
        self.eye_state_history.append((current_time, is_closed))
        # 清理超过窗口长度的旧数据
        while self.eye_state_history and self.eye_state_history[0][0] < current_time - self.PERCLOS_WINDOW_SEC:
            self.eye_state_history.popleft()
        if len(self.eye_state_history) == 0:
            self.current_perclos = 0.0
            return
        closed_count = sum(1 for _, closed in self.eye_state_history if closed)
        self.current_perclos = (closed_count / len(self.eye_state_history)) * 100.0

    def process_eye_and_perclos(self, ear, current_time, warnings, fatigue_level):
        """
        处理眼睛闭合、眨眼检测以及 PERCLOS 计算

        功能：
            - 根据 EAR 判断当前帧是否闭眼，更新滑动窗口 PERCLOS
            - 记录闭眼持续时间，触发单次闭眼时长预警
            - 记录眨眼事件，计算眨眼频率
            - 根据 PERCLOS 阈值和眨眼频率更新疲劳等级

        参数：
            ear: float，当前帧的眼睛纵横比
            current_time: float，当前时间戳
            warnings: list，用于存储警告字符串的列表（会修改）
            fatigue_level: str，当前的疲劳等级（会修改）

        返回：
            tuple (new_fatigue_level, updated_warnings)

        使用示例：
            fatigue_level, warnings = detector.process_eye_and_perclos(ear, time.time(), warnings, fatigue_level)
        """
        # 判断当前是否闭眼
        is_closed = ear < self.EYE_AR_THRESH
        # 更新 PERCLOS 滑动窗口
        self.perclos_sliding_window(is_closed, current_time)

        # 单次闭眼时长预警
        if is_closed:
            if self.eye_closed_start is None:
                self.eye_closed_start = current_time
            else:
                close_duration = current_time - self.eye_closed_start
                if close_duration > self.CLOSE_EYE_DANGER_SEC:
                    msg = "疲劳：单次闭眼超过2秒"
                    warnings.append(msg)
                    self.log_message(msg)
                    fatigue_level = "疲劳"
                elif close_duration > self.CLOSE_EYE_WARN_SEC:
                    msg = "预警：单次闭眼超过1秒"
                    warnings.append(msg)
                    self.log_message(msg)
                    if fatigue_level == "正常":
                        fatigue_level = "预警"
        else:
            if self.eye_closed_start is not None:
                # 一次眨眼结束，记录眨眼事件
                self.blink_event_times.append(current_time)
                self.eye_closed_start = None

        # 清理超过1分钟的眨眼记录（用于频率统计）
        while self.blink_event_times and self.blink_event_times[0] < current_time - 60:
            self.blink_event_times.popleft()

        # 眨眼频率判断
        blinks_last_min = len(self.blink_event_times)
        low_blink_window_ready = False
        if self.first_observation_time is not None:
            low_blink_window_ready = (current_time - self.first_observation_time) >= self.BLINK_LOW_FREQ_DELAY_SEC
        if low_blink_window_ready and blinks_last_min < self.BLINK_FREQ_FATIGUE_MIN and blinks_last_min > 0:
            msg = "轻度疲劳：眨眼频率 < 5次/分钟"
            warnings.append(msg)
            self.log_message(msg)
            if fatigue_level == "正常":
                fatigue_level = "轻度疲劳"
        elif blinks_last_min > self.BLINK_FREQ_SEVERE_MAX:
            msg = "严重疲劳：眨眼频率 > 15次/分钟"
            warnings.append(msg)
            self.log_message(msg)
            fatigue_level = "严重疲劳"

        # PERCLOS 阈值判断（使用实时计算的 self.current_perclos）
        perclos = self.current_perclos
        perclos_window_ready = False
        if self.eye_state_history:
            observation_span = current_time - self.eye_state_history[0][0]
            perclos_window_ready = observation_span >= 20 and len(self.eye_state_history) >= 30
        if perclos_window_ready and perclos > self.PERCLOS_SEVERE_MIN:
            msg = f"严重疲劳：PERCLOS = {perclos:.1f}% > {self.PERCLOS_SEVERE_MIN:.1f}%"
            warnings.append(msg)
            self.log_message(msg)
            fatigue_level = "严重疲劳"
        elif perclos_window_ready and perclos > self.PERCLOS_FATIGUE_MIN:
            msg = f"疲劳：PERCLOS = {perclos:.1f}% > {self.PERCLOS_FATIGUE_MIN:.1f}%"
            warnings.append(msg)
            self.log_message(msg)
            if fatigue_level != "严重疲劳":
                fatigue_level = "疲劳"
        elif perclos_window_ready and perclos > self.PERCLOS_WARN_MIN:
            msg = f"轻度疲劳：PERCLOS = {perclos:.1f}% > {self.PERCLOS_WARN_MIN:.1f}%"
            warnings.append(msg)
            self.log_message(msg)
            if fatigue_level == "正常":
                fatigue_level = "轻度疲劳"

        return fatigue_level, warnings

    # ---------- 打哈欠 ----------
    def process_yawn(self, mar, current_time, warnings, fatigue_level):
        """
        处理打哈欠检测

        功能：
            根据 MAR 阈值判断是否张嘴（打哈欠），记录哈欠开始和结束时间。
            统计1分钟内的哈欠次数，根据频率更新疲劳等级。

        参数：
            mar: float，当前帧的嘴巴纵横比
            current_time: float，当前时间戳
            warnings: list，警告列表
            fatigue_level: str，当前疲劳等级

        返回：
            tuple (new_fatigue_level, updated_warnings)

        使用示例：
            fatigue_level, warnings = detector.process_yawn(mar, time.time(), warnings, fatigue_level)
        """
        if mar > self.MAR_THRESH:
            if not self.is_yawn_active:
                self.is_yawn_active = True
                self.yawn_start_time = current_time
        else:
            if self.is_yawn_active:
                yawn_duration = current_time - self.yawn_start_time
                if yawn_duration >= 0.1:  # 有效哈欠
                    self.yawn_event_times.append(current_time)
                self.is_yawn_active = False

        # 清理超过1分钟的哈欠记录
        while self.yawn_event_times and self.yawn_event_times[0] < current_time - self.YAWN_WINDOW_SEC:
            self.yawn_event_times.popleft()

        yawn_freq = len(self.yawn_event_times)
        if yawn_freq > self.YAWN_FREQ_SEVERE_MIN:
            msg = "严重疲劳：打哈欠 > 5次/分钟"
            warnings.append(msg)
            self.log_message(msg)
            fatigue_level = "严重疲劳"
        elif yawn_freq > self.YAWN_FREQ_FATIGUE_MIN:
            msg = "轻度疲劳：打哈欠 > 2次/分钟"
            warnings.append(msg)
            self.log_message(msg)
            if fatigue_level != "严重疲劳":
                fatigue_level = "轻度疲劳"
        return fatigue_level, warnings

    def roll_difference(self, roll):
        """当前横滚角相对于校准基准的最短有符号角差，单位为度。"""
        return float((roll - self.roll_baseline + 180.0) % 360.0 - 180.0)

    # ---------- 头部姿态处理 ----------
    def process_head_pose(self, pitch, roll, head_pose_valid, current_time, warnings, fatigue_level):
        """
        处理头部姿态相关事件

        功能：
            基于基准线计算 Pitch 和 Roll 偏差，检测点头、前倾、侧倾事件。
            记录点头、前倾、侧倾事件的时间戳，统计1分钟内的发生频率，
            根据点头频率和单次前倾/侧倾事件更新疲劳等级。

        参数：
            pitch: float，当前帧的俯仰角
            roll: float，当前帧的滚转角
            head_pose_valid: bool，头部姿态计算是否有效
            current_time: float，当前时间戳
            warnings: list，警告列表
            fatigue_level: str，当前疲劳等级

        返回：
            tuple (new_fatigue_level, updated_warnings)

        使用示例：
            fatigue_level, warnings = detector.process_head_pose(pitch, roll, ok, time.time(), warnings, fatigue_level)
        """
        if not head_pose_valid:
            return fatigue_level, warnings

        pitch_dev = pitch - self.pitch_baseline
        roll_dev = abs(self.roll_difference(roll))

        # 点头检测（偏差>10°且持续>0.5秒）
        if pitch_dev > self.HEAD_PITCH_NOD_THRESH:
            if not self.is_nodding:
                # 点头开始，记录开始时间
                self.is_nodding = True
                self.nod_start_time = current_time
            # 正在点头中：什么都不做，等待点头结束
        else:
            # 点头结束（角度恢复到阈值以下）
            if self.is_nodding:
                nod_duration = current_time - self.nod_start_time
                if nod_duration > self.HEAD_PITCH_NOD_DUR_SEC:
                    self.nod_event_times.append(self.nod_start_time)  # 记录点头事件
                self.is_nodding = False

        # 头部前倾检测（偏差>15°且持续>1秒）
        if pitch_dev > self.HEAD_PITCH_LEAN_THRESH:
            if not self.is_leaning:
                self.is_leaning = True
                self.lean_start_time = current_time
            # 正在前倾中：等待结束
        else:
            if self.is_leaning:
                lean_duration = current_time - self.lean_start_time
                if lean_duration > self.HEAD_PITCH_LEAN_DUR_SEC:
                    self.lean_event_times.append(self.lean_start_time)
                    msg = "轻度疲劳：头部前倾超过1秒"
                    warnings.append(msg)
                    self.log_message(msg)
                    if fatigue_level == "正常":
                        fatigue_level = "轻度疲劳"
                self.is_leaning = False

        # 侧倾检测（Roll偏差>12°且持续>1秒）
        if roll_dev > self.HEAD_ROLL_TILT_THRESH:
            if not self.is_tilting:
                self.is_tilting = True
                self.tilt_start_time = current_time
            # 正在侧倾中：等待结束
        else:
            if self.is_tilting:
                tilt_duration = current_time - self.tilt_start_time
                if tilt_duration > self.HEAD_ROLL_TILT_DUR_SEC:
                    self.tilt_event_times.append(self.tilt_start_time)
                    msg = f"轻度疲劳：头部侧倾超过{self.HEAD_ROLL_TILT_DUR_SEC:g}秒"
                    warnings.append(msg)
                    self.log_message(msg)
                    if fatigue_level == "正常":
                        fatigue_level = "轻度疲劳"
                self.is_tilting = False

        # 清理过期事件（1分钟窗口）
        while self.nod_event_times and self.nod_event_times[0] < current_time - self.NOD_WINDOW_SEC:
            self.nod_event_times.popleft()
        while self.lean_event_times and self.lean_event_times[0] < current_time - self.NOD_WINDOW_SEC:
            self.lean_event_times.popleft()
        while self.tilt_event_times and self.tilt_event_times[0] < current_time - self.NOD_WINDOW_SEC:
            self.tilt_event_times.popleft()

        # 点头频率疲劳判断
        nod_freq = len(self.nod_event_times)
        if nod_freq >= self.NOD_PER_MINUTE_WARN:
            msg = "轻度疲劳：1分钟内点头≥3次"
            warnings.append(msg)
            self.log_message(msg)
            if fatigue_level not in ["严重疲劳", "轻度疲劳"]:
                fatigue_level = "轻度疲劳"

        return fatigue_level, warnings

    # ---------- 核心处理函数 ----------
    def analyze_frame(self, frame, continuous_drive_hours=0.0):
        current_time = time.time()
        rgb = cv2.cvtColor(frame, cv2.COLOR_BGR2RGB)
        results = self.face_mesh.process(rgb)
        h, w, _ = frame.shape

        ear = mar = pitch = yaw = roll = 0.0
        face_detected = results.multi_face_landmarks is not None
        head_pose_valid = False

        if face_detected:
            landmarks = results.multi_face_landmarks[0]

            left_eye_idx = [33, 160, 158, 133, 153, 144]
            left_eye_pts = [(int(landmarks.landmark[idx].x * w), int(landmarks.landmark[idx].y * h)) for idx in left_eye_idx]
            right_eye_idx = [362, 385, 387, 263, 373, 380]
            right_eye_pts = [(int(landmarks.landmark[idx].x * w), int(landmarks.landmark[idx].y * h)) for idx in right_eye_idx]
            mouth_idx = [13, 14, 61, 291]
            mouth_pts = [(int(landmarks.landmark[idx].x * w), int(landmarks.landmark[idx].y * h)) for idx in mouth_idx]

            left_ear = self.eye_aspect_ratio(left_eye_pts)
            right_ear = self.eye_aspect_ratio(right_eye_pts)
            ear = (left_ear + right_ear) / 2.0
            mar = self.mouth_aspect_ratio(mouth_pts)
            pitch, yaw, roll, head_pose_valid = self.get_head_pose(landmarks, w, h)

        if not self.calibrated:
            if self.calibration_start is None:
                self.calibration_start = current_time
            if self.first_observation_time is None:
                self.first_observation_time = current_time
            self.observed_frame_count += 1
            observed_duration_sec = max(0.0, current_time - self.first_observation_time)
            face_window_ready = self.observed_frame_count >= self.MIN_FACE_WINDOW_FRAMES and observed_duration_sec >= self.MIN_FACE_WINDOW_SEC
            self.calibration(pitch, roll, face_detected, head_pose_valid, current_time)

            preview_warnings = []
            preview_level = "正常"
            if face_detected and face_window_ready:
                preview_level, preview_warnings = self.process_eye_and_perclos(ear, current_time, preview_warnings, preview_level)
                preview_level, preview_warnings = self.process_yawn(mar, current_time, preview_warnings, preview_level)

            return {
                "faceDetected": face_detected,
                "headPoseValid": head_pose_valid,
                "calibrated": False,
                "calibrationInProgress": True,
                "observationReady": face_window_ready,
                "fatigueLevel": preview_level,
                "fatigueRawLevel": "校准中",
                "alerts": preview_warnings,
                "ruleHits": [preview_level] if preview_level != "正常" else [],
                "warnings": [] if face_detected else ["未检测到人脸"],
                "ear": ear,
                "mar": mar,
                "pitch": pitch,
                "roll": roll,
                "pitchBaseline": self.pitch_baseline,
                "rollBaseline": self.roll_baseline,
                "headPitchDiff": pitch - self.pitch_baseline if head_pose_valid else 0.0,
                "headRollDiff": self.roll_difference(roll) if head_pose_valid else 0.0,
                "eyeCloseDurationSec": 0.0 if self.eye_closed_start is None else max(0.0, current_time - self.eye_closed_start),
                "blinkFreqPerMinute": len(self.blink_event_times) if face_window_ready else None,
                "perclos": self.current_perclos if face_window_ready else None,
                "yawnFreqPerMinute": len(self.yawn_event_times) if face_window_ready else None,
                "nodFreqPerMinute": None,
                "continuousDriveHours": continuous_drive_hours,
                "headPitchDurationSec": None,
                "headRollDurationSec": None,
                "observedFrameCount": self.observed_frame_count,
                "observedDurationSec": observed_duration_sec,
            }

        if self.first_observation_time is None:
            self.first_observation_time = current_time
        self.observed_frame_count += 1
        observed_duration_sec = max(0.0, current_time - self.first_observation_time)
        observation_ready = self.observed_frame_count >= self.MIN_OBSERVATION_FRAMES and observed_duration_sec >= self.MIN_OBSERVATION_SEC

        if not observation_ready:
            preview_warnings = []
            preview_level = "正常"
            if face_detected:
                preview_level, preview_warnings = self.process_eye_and_perclos(ear, current_time, preview_warnings, preview_level)
                preview_level, preview_warnings = self.process_yawn(mar, current_time, preview_warnings, preview_level)
            return {
                "faceDetected": face_detected,
                "headPoseValid": head_pose_valid,
                "calibrated": True,
                "calibrationInProgress": False,
                "observationReady": False,
                "fatigueLevel": preview_level,
                "fatigueRawLevel": "观察中",
                "alerts": preview_warnings,
                "ruleHits": [preview_level] if preview_level != "正常" else [],
                "warnings": [] if face_detected else ["未检测到人脸"],
                "ear": ear,
                "mar": mar,
                "pitch": pitch,
                "roll": roll,
                "pitchBaseline": self.pitch_baseline,
                "rollBaseline": self.roll_baseline,
                "headPitchDiff": pitch - self.pitch_baseline if head_pose_valid else 0.0,
                "headRollDiff": self.roll_difference(roll) if head_pose_valid else 0.0,
                "eyeCloseDurationSec": 0.0 if self.eye_closed_start is None else max(0.0, current_time - self.eye_closed_start),
                "blinkFreqPerMinute": len(self.blink_event_times),
                "perclos": self.current_perclos,
                "yawnFreqPerMinute": len(self.yawn_event_times),
                "nodFreqPerMinute": None,
                "continuousDriveHours": continuous_drive_hours,
                "headPitchDurationSec": None,
                "headRollDurationSec": None,
                "observedFrameCount": self.observed_frame_count,
                "observedDurationSec": observed_duration_sec,
            }

        warnings = []
        fatigue_level = "正常"

        if face_detected:
            fatigue_level, warnings = self.process_eye_and_perclos(ear, current_time, warnings, fatigue_level)
            fatigue_level, warnings = self.process_yawn(mar, current_time, warnings, fatigue_level)
            fatigue_level, warnings = self.process_head_pose(pitch, roll, head_pose_valid, current_time, warnings, fatigue_level)

        eye_close_duration = 0.0
        if self.eye_closed_start is not None:
            eye_close_duration = current_time - self.eye_closed_start

        head_pitch_duration = 0.0
        if self.is_nodding and self.nod_start_time is not None:
            head_pitch_duration = current_time - self.nod_start_time
        elif self.is_leaning and self.lean_start_time is not None:
            head_pitch_duration = max(head_pitch_duration, current_time - self.lean_start_time)

        head_roll_duration = 0.0
        if self.is_tilting and self.tilt_start_time is not None:
            head_roll_duration = current_time - self.tilt_start_time

        return {
            "faceDetected": face_detected,
            "headPoseValid": head_pose_valid,
            "calibrated": True,
            "calibrationInProgress": False,
            "observationReady": True,
            "fatigueLevel": fatigue_level,
            "fatigueRawLevel": fatigue_level,
            "alerts": warnings,
            "ruleHits": [fatigue_level] if fatigue_level != "正常" else [],
            "warnings": warnings,
            "ear": ear,
            "mar": mar,
            "pitch": pitch,
            "roll": roll,
            "pitchBaseline": self.pitch_baseline,
            "rollBaseline": self.roll_baseline,
            "headPitchDiff": pitch - self.pitch_baseline if head_pose_valid else 0.0,
            "headRollDiff": self.roll_difference(roll) if head_pose_valid else 0.0,
            "eyeCloseDurationSec": eye_close_duration,
            "blinkFreqPerMinute": len(self.blink_event_times),
            "perclos": self.current_perclos,
            "yawnFreqPerMinute": len(self.yawn_event_times),
            "nodFreqPerMinute": len(self.nod_event_times),
            "continuousDriveHours": continuous_drive_hours,
            "headPitchDurationSec": head_pitch_duration,
            "headRollDurationSec": head_roll_duration,
            "observedFrameCount": self.observed_frame_count,
            "observedDurationSec": max(0.0, current_time - self.first_observation_time) if self.first_observation_time is not None else 0.0,
        }


    def infer(self, frame, continuous_drive_hours: float = 0.0):
        return self.analyze_frame(frame, continuous_drive_hours=continuous_drive_hours)


FatigueDetector = FatigueEngine
