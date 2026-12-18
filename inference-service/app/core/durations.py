from collections import OrderedDict
from threading import Lock
import time


class LabelTimer:
    """按会话和类别记录连续命中的起点，输入毫秒时间戳，输出秒数。"""

    def __init__(self, missing_ms: int = 0):
        self._missing_ms = missing_ms
        self._sessions = OrderedDict()
        self._lock = Lock()

    def update(self, session_id: str | None, labels: set[str], timestamp: int | None) -> dict[str, float]:
        if not session_id:
            return {label: 0.0 for label in labels}
        now = timestamp if timestamp is not None else time.time_ns() // 1_000_000
        with self._lock:
            previous, last_hit, starts = self._sessions.get(session_id, (now, now, {}))
            if now < previous:  # 迟到帧不能改变已处理的计时状态
                return {label: 0.0 for label in labels}
            # 兼容旧终端的 4 秒采样间隔，超过 8 秒没有命中则重新计时。
            if now - last_hit > 8_000:
                starts = {}
            if labels:
                starts = {label: starts.get(label, now) for label in labels}
                last_hit = now
            elif not self._missing_ms or now - last_hit > self._missing_ms:
                starts = {}
            self._sessions[session_id] = now, last_hit, starts
            self._sessions.move_to_end(session_id)
            if len(self._sessions) > 4096:
                self._sessions.popitem(last=False)
            return {label: (now - starts[label]) / 1000.0 for label in labels}
