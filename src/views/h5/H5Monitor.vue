<template>
  <div class="monitor-page">
    <div class="camera-stage">
      <div class="stage-badge">{{ running ? '监控中' : '准备中' }}</div>
      <button class="end-inline" :disabled="stopping || (starting && !running)" @click="toggleMonitor">{{ running ? '结束行程' : '开始行程' }}</button>

      <div v-if="cameraReady" class="camera-area camera-video-wrap">
        <video ref="videoRef" class="camera-video" autoplay playsinline webkit-playsinline muted></video>
      </div>
      <div v-else class="camera-area camera-placeholder">
        <div>{{ running ? '摄像头未接入' : '等待开始行程' }}</div>
        <div class="camera-tip">{{ cameraError || (running ? '摄像头暂不可用' : '如需继续监控，请重新开始行程并授权摄像头。') }}</div>
        <button class="camera-btn" :disabled="stopping || starting" @click="startCamera">{{ running ? '重新连接摄像头' : '授权摄像头并开始行程' }}</button>
      </div>

      <canvas ref="captureCanvasRef" class="capture-canvas"></canvas>
      <div class="score-float">安全分 {{ monitor.safetyScore ?? '--' }}</div>
      <div class="time-float">{{ monitor.durationMinutes || 0 }} min</div>
    </div>

    <div class="monitor-tip-card">
      <div class="monitor-tip-title">实时传输说明</div>
      <div class="monitor-tip-text">{{ uploadTip }}</div>
      <div class="monitor-tip-text">识别状态：{{ realtimeStatus }}</div>
      <div v-if="videoStatus" class="monitor-tip-text">视频传输：{{ videoStatus }}</div>
      <div v-if="sessionId" class="monitor-tip-text">会话号：{{ sessionId }}</div>
      <div v-if="trtcSession?.roomId" class="monitor-tip-text">TRTC 房间：{{ trtcSession.roomId }}</div>
    </div>

    <div class="record-head"><span>实时违规</span><span>{{ monitor.currentAlert ? '最新提醒' : '暂无' }}</span></div>
    <div v-if="monitor.currentAlert" class="alert-row">
      <div>
        <div class="alert-title">{{ monitor.currentAlert.type }}</div>
        <div class="alert-text">{{ monitor.currentAlert.voiceText }}</div>
        <div class="alert-text">{{ monitor.currentAlert.time || '刚刚' }}</div>
      </div>
      <div class="alert-level">{{ monitor.currentAlert.level }}</div>
    </div>
    <div v-else class="empty-card">当前暂无实时违规提醒，检测到异常后会在这里展示。</div>

    <div class="record-head"><span>违规记录</span><span>{{ monitor.violations?.length || 0 }} 条</span></div>
    <div v-if="monitor.violations?.length" class="violation-list">
      <div v-for="item in monitor.violations" :key="item.id" class="alert-row violation-item">
        <div>
          <div class="alert-title">{{ item.type }}</div>
          <div class="alert-text">{{ item.voiceText }}</div>
          <div class="alert-text">{{ item.time || '--' }}</div>
        </div>
        <div class="alert-level">{{ item.level }}</div>
      </div>
    </div>

    <div v-if="showAlertModal" class="modal-mask"></div>
    <div v-if="showAlertModal && monitor.currentAlert" class="alert-modal">
      <div class="alert-modal-title">检测到违规提醒</div>
      <div class="alert-modal-text">{{ monitor.currentAlert.voiceText }}</div>
      <div class="alert-modal-text">时间：{{ monitor.currentAlert.time || '刚刚' }}</div>
    </div>
  </div>
</template>

<script setup lang="ts">
import { nextTick, onBeforeUnmount, onMounted, ref } from 'vue';
import TRTC from 'trtc-js-sdk';
import { fetchDriverCurrentMonitor, getCurrentRealtimeSession, heartbeatRealtimeSession, inferRealtimeFrame, ingestAlgorithmEvent, startRealtimeSession, stopRealtimeSession, type DriverRealtimeSession, type RealtimeInferResult } from '@/src/api/realtime-monitor';

const INFERENCE_INTERVAL_MS = 1500;
const alertCooldownMap = new Map<string, number>();
const ALERT_COOLDOWN_MS = 20000;

type AlertItem = {
  id: string;
  type: string;
  voiceText: string;
  level: string;
  time?: string;
  durationSeconds?: number;
  confidence?: number;
  violationType?: number;
  description?: string;
  eventCode?: string;
  audioUrl?: string;
};

type MonitorState = {
  safetyScore: number | null;
  durationMinutes: number;
  currentAlert: AlertItem | null;
  violations: AlertItem[];
};

const videoRef = ref<HTMLVideoElement | null>(null);
const captureCanvasRef = ref<HTMLCanvasElement | null>(null);
const mediaStream = ref<MediaStream | null>(null);
const cameraReady = ref(false);
const cameraError = ref('请授权摄像头后开始实时监控');
const running = ref(false);
const realtimeStatus = ref('未连接');
const showAlertModal = ref(false);
const uploadTip = ref('摄像头每 1.5 秒尝试采样一次。上一帧尚在处理时跳过本次采样。');
const sessionId = ref('');
const trtcSession = ref<DriverRealtimeSession | null>(null);
const videoStatus = ref('');
const starting = ref(false);
const stopping = ref(false);
const recordedChunks = ref<Blob[]>([]);
const mediaRecorder = ref<MediaRecorder | null>(null);
const emptyMonitor = (): MonitorState => ({
  safetyScore: null,
  durationMinutes: 0,
  currentAlert: null,
  violations: [],
});
const monitor = ref<MonitorState>(emptyMonitor());
let durationTimer: number | null = null;
let heartbeatTimer: number | null = null;
let inferTimer: number | null = null;
let monitorPollTimer: number | null = null;
let alertTimer: number | null = null;

// Each run owns its pending requests, including reconnects using the same session ID.
type MonitorRun = {
  id: string;
  controller: AbortController;
  inferring: boolean;
  polling: boolean;
  lastAlertId?: string;
  client?: ReturnType<typeof TRTC.createClient>;
  publication?: ReturnType<typeof TRTC.createStream>;
  videoTrack?: MediaStreamTrack;
};
let activeRun: MonitorRun | null = null;
let lifecycle = 0;

const beginRun = (session: DriverRealtimeSession): MonitorRun => {
  activeRun?.controller.abort();
  activeRun = { id: session.sessionId, controller: new AbortController(), inferring: false, polling: false };
  trtcSession.value = session;
  sessionId.value = session.sessionId;
  running.value = true;
  return activeRun;
};

const isActive = (run: MonitorRun) =>
  run === activeRun && !run.controller.signal.aborted && running.value && sessionId.value === run.id;

const ALERT_TEXT_MAP: Record<string, string> = {
  fatigue_head_pose_mild: '警告，您长时间头部姿态异常，存在疲劳驾驶风险，请注意休息',
  fatigue_nodding_mild: '警告，您出现点头瞌睡迹象，请保持清醒',
  fatigue_eyes_closed_mild: '警告，您闭眼时间偏长，存在疲劳驾驶风险，请保持清醒',
  fatigue_perclos_mild: '警告，您闭眼比例偏高，存在疲劳驾驶风险，请注意休息',
  fatigue_blink_mild: '警告，您眨眼频率异常，存在疲劳驾驶风险，请保持清醒',
  fatigue_yawn_mild: '警告，您频繁打哈欠，存在疲劳驾驶风险，请注意提神',
  fatigue_head_pose_severe: '警告，您长时间头部姿态严重异常，请立即停车休息',
  fatigue_nodding_severe: '警告，您频繁点头瞌睡，处于疲劳状态，请立即停车',
  fatigue_eyes_closed_severe: '警告，您闭眼时间过长，处于严重疲劳状态，请立即停车休息',
  fatigue_perclos_severe: '警告，您闭眼比例严重超标，请立即停车休息',
  fatigue_blink_severe: '警告，您频繁眨眼，处于疲劳状态，请立即停车休息',
  fatigue_yawn_severe: '警告，您频繁打哈欠，处于严重疲劳状态，请就近停车休息',
  distraction_smoking_mild: '警告，监测到您正在抽烟，请勿分心驾驶',
  distraction_phone_mild: '警告，监测到您正在使用手机，请勿分心驾驶',
  distraction_drinking_mild: '警告，监测到您正在喝水，请勿分心驾驶',
  distraction_eating_mild: '警告，监测到您正在进食，请勿分心驾驶',
  distraction_smoking_severe: '警告，您开车抽烟，严重影响行车安全，请立即停止',
  distraction_phone_severe: '警告，您开车使用手机，严重影响行车安全，请立即放下手机',
  distraction_drinking_severe: '警告，您开车喝水，影响行车安全，请立即停止',
  distraction_eating_severe: '警告，您开车进食，影响行车安全，请立即停止',
  distraction_alcohol_severe: '警告，疑似酒驾，属于严重违法行为，请立即靠边停车',
  emotion_angry_mild: '警告，监测到您情绪有些激动，请深呼吸，保持平稳心态',
  emotion_excited_mild: '警告，监测到您情绪较为兴奋，请稳定情绪，注意控制车速',
  emotion_negative_mild: '警告，监测到您情绪有些低落，请保持心情平稳，安全驾驶',
  emotion_angry_severe: '警告，您情绪愤怒，存在路怒风险，请冷静，不要开斗气车',
  emotion_excited_severe: '警告，您情绪过度兴奋，容易超速行驶，请减速慢行',
  emotion_negative_severe: '警告，您情绪异常低落，注意力可能不集中，请停车调整心态',
};

const inferCodeMap: Record<string, { eventCode: string; type: string; voiceText: string; level: string; audioFile: string }> = {
  nodding: { eventCode: 'nodding', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_nodding_severe, level: 'high', audioFile: 'fatigue_nodding_severe.mp3' },
  eyes_closed: { eventCode: 'eyes_closed', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_eyes_closed_severe, level: 'high', audioFile: 'fatigue_eyes_closed_severe.mp3' },
  perclos_high: { eventCode: 'perclos_high', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_perclos_severe, level: 'high', audioFile: 'fatigue_perclos_severe.mp3' },
  blink_frequent: { eventCode: 'blink_frequent', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_blink_mild, level: 'medium', audioFile: 'fatigue_blink_mild.mp3' },
  yawn_frequent: { eventCode: 'yawn_frequent', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_yawn_mild, level: 'medium', audioFile: 'fatigue_yawn_mild.mp3' },
  head_pose_sustained: { eventCode: 'head_pose_sustained', type: '疲劳驾驶', voiceText: ALERT_TEXT_MAP.fatigue_head_pose_mild, level: 'medium', audioFile: 'fatigue_head_pose_mild.mp3' },
  phone_use: { eventCode: 'phone_use', type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_phone_severe, level: 'high', audioFile: 'distraction_phone_severe.mp3' },
  smoking: { eventCode: 'smoking', type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_smoking_mild, level: 'medium', audioFile: 'distraction_smoking_mild.mp3' },
  drinking: { eventCode: 'drinking', type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_drinking_mild, level: 'low', audioFile: 'distraction_drinking_mild.mp3' },
  alcohol_drinking: { eventCode: 'alcohol_drinking', type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_alcohol_severe, level: 'high', audioFile: 'distraction_alcohol_severe.mp3' },
  eating: { eventCode: 'eating', type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_eating_mild, level: 'medium', audioFile: 'distraction_eating_mild.mp3' },
  angry_emotion: { eventCode: 'angry_emotion', type: '情绪异常', voiceText: ALERT_TEXT_MAP.emotion_angry_severe, level: 'high', audioFile: 'emotion_angry_severe.mp3' },
  negative_emotion: { eventCode: 'negative_emotion', type: '情绪异常', voiceText: ALERT_TEXT_MAP.emotion_negative_severe, level: 'medium', audioFile: 'emotion_negative_severe.mp3' },
  excited_emotion: { eventCode: 'excited_emotion', type: '情绪异常', voiceText: ALERT_TEXT_MAP.emotion_excited_mild, level: 'low', audioFile: 'emotion_excited_mild.mp3' },
};

const bindStreamToVideo = async (stream: MediaStream) => {
  await nextTick();
  const video = videoRef.value;
  if (!video) return;
  video.srcObject = stream;
  video.muted = true;
  video.playsInline = true;
  video.setAttribute('playsinline', 'true');
  video.setAttribute('webkit-playsinline', 'true');
  await video.play();
};

const startDuration = () => {
  stopDuration();
  durationTimer = window.setInterval(() => {
    monitor.value = { ...monitor.value, durationMinutes: monitor.value.durationMinutes + 1 };
  }, 60000);
};

const buildAlertKey = (item: Partial<AlertItem> | null | undefined) => {
  if (!item) return '';
  return String(item.eventCode || item.description || item.voiceText || item.type || 'unknown');
};

const speakAlert = (text: string) => {
  if (!text || typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    window.speechSynthesis.cancel();
    const utterance = new SpeechSynthesisUtterance(text);
    utterance.lang = 'zh-CN';
    utterance.rate = 1;
    utterance.pitch = 1;
    utterance.volume = 1;
    window.speechSynthesis.speak(utterance);
  } catch {
    // noop
  }
};

const activateSpeech = () => {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  try {
    const utterance = new SpeechSynthesisUtterance('');
    utterance.volume = 0;
    window.speechSynthesis.speak(utterance);
    window.speechSynthesis.cancel();
  } catch {
    // noop
  }
};

const presentAlertOnce = (item: AlertItem & { audioUrl?: string }) => {
  const alertKey = buildAlertKey(item);
  if (!alertKey) return;
  const now = Date.now();
  const lastTriggeredAt = alertCooldownMap.get(alertKey);
  if (lastTriggeredAt != null && now - lastTriggeredAt < ALERT_COOLDOWN_MS) {
    return;
  }
  alertCooldownMap.set(alertKey, now);
  speakAlert(item.voiceText);
  monitor.value = {
    ...monitor.value,
    currentAlert: item,
  };
  showAlertModal.value = true;
  if (alertTimer) window.clearTimeout(alertTimer);
  alertTimer = window.setTimeout(() => {
    showAlertModal.value = false;
  }, 3000);
};

const normalizeMonitorAlert = (item: AlertItem | null | undefined): AlertItem | null => {
  if (!item) return null;
  const key = item.audioUrl?.split('/').pop()?.replace('.mp3', '');
  const voiceText = key && ALERT_TEXT_MAP[key] ? ALERT_TEXT_MAP[key] : item.voiceText;
  if (key?.startsWith('distraction_')) {
    return { ...item, type: '分心驾驶', voiceText };
  }
  if (key?.startsWith('emotion_')) {
    return { ...item, type: '情绪异常', voiceText };
  }
  if (key?.startsWith('fatigue_')) {
    return { ...item, type: '疲劳驾驶', voiceText };
  }
  const desc = item.description || item.voiceText || '';
  if (desc.includes('喝水')) return { ...item, type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_drinking_mild };
  if (desc.includes('抽烟')) return { ...item, type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_smoking_mild };
  if (desc.includes('进食')) return { ...item, type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_eating_mild };
  if (desc.includes('手机')) return { ...item, type: '分心驾驶', voiceText: ALERT_TEXT_MAP.distraction_phone_mild };
  return { ...item, voiceText };
};

const syncMonitorState = async (run: MonitorRun) => {
  if (!isActive(run) || run.polling) return;
  run.polling = true;
  try {
    const current = await fetchDriverCurrentMonitor(run.controller.signal).catch(() => null);
    if (!isActive(run) || !current || current.tripStatus !== 'running') return;
    const currentAlert = normalizeMonitorAlert(current.currentAlert);
    monitor.value = {
      safetyScore: current.safetyScore ?? monitor.value.safetyScore,
      durationMinutes: Number(current.durationMinutes ?? 0),
      currentAlert,
      violations: (current.violations || []).map(item => normalizeMonitorAlert(item) as AlertItem),
    };
    if (currentAlert && currentAlert.id !== run.lastAlertId) {
      run.lastAlertId = currentAlert.id;
      presentAlertOnce(currentAlert);
    }
  } finally {
    run.polling = false;
  }
};

const stopDuration = () => {
  if (durationTimer) {
    window.clearInterval(durationTimer);
    durationTimer = null;
  }
};

const startHeartbeat = (run: MonitorRun) => {
  stopHeartbeat();
  heartbeatTimer = window.setInterval(async () => {
    if (!isActive(run)) return;
    await heartbeatRealtimeSession({ sessionId: run.id, networkStatus: 'good', pushing: true }, run.controller.signal).catch(() => undefined);
  }, 10000);
};

const stopHeartbeat = () => {
  if (heartbeatTimer) {
    window.clearInterval(heartbeatTimer);
    heartbeatTimer = null;
  }
};

const playAlert = (type: string, voiceText: string, level: string, extra: Partial<AlertItem> = {}) => {
  const alert: AlertItem = {
    id: `${type}-${Date.now()}`,
    type,
    voiceText,
    level,
    time: new Date().toLocaleString(),
    ...extra,
  };
  presentAlertOnce(normalizeMonitorAlert(alert) ?? alert);
};

const warmupFatigueCodes = new Set(['perclos_high', 'blink_frequent', 'yawn_frequent', 'head_pose_sustained']);
const pickAlertFromInference = (result: RealtimeInferResult) => {
  const violations = Array.isArray(result.violations) ? result.violations : [];
  const visibleEvent = result.normalizedEvents?.find(event => event.eventCode && inferCodeMap[event.eventCode]);
  if (visibleEvent?.eventCode) {
    const matchedViolation = violations.find((item) => {
      const typeText = `${item.type || ''} ${item.label || ''}`.toLowerCase();
      if (visibleEvent.rawType && typeText.includes(String(visibleEvent.rawType).toLowerCase())) return true;
      if (visibleEvent.rawLabel && typeText.includes(String(visibleEvent.rawLabel).toLowerCase())) return true;
      return false;
    });
    return {
      ...inferCodeMap[visibleEvent.eventCode],
      level: visibleEvent.level === '严重' ? 'high' : visibleEvent.level === '中度' ? 'medium' : inferCodeMap[visibleEvent.eventCode].level,
      confidence: visibleEvent.confidence,
      remark: visibleEvent.remark,
      rawType: visibleEvent.rawType,
      rawLabel: visibleEvent.rawLabel,
      audioUrl: matchedViolation?.audioUrl || `/audio/${inferCodeMap[visibleEvent.eventCode].audioFile}`,
    };
  }
  return null;
};

const captureAndInfer = async (run: MonitorRun) => {
  if (!isActive(run) || run.inferring) return;
  const video = videoRef.value;
  const canvas = captureCanvasRef.value;
  if (!video || !canvas || video.readyState < 2) return;

  run.inferring = true;
  try {
    canvas.width = video.videoWidth || 320;
    canvas.height = video.videoHeight || 240;
    const ctx = canvas.getContext('2d');
    if (!ctx) return;
    ctx.drawImage(video, 0, 0, canvas.width, canvas.height);
    const timestamp = Date.now();
    const imageBase64 = canvas.toDataURL('image/jpeg', 0.6).split(',')[1];
    const { signal } = run.controller;
    const result = await inferRealtimeFrame({
      imageBase64,
      sessionId: run.id,
      timestamp,
      continuousDriveHours: Math.max(0, monitor.value.durationMinutes / 60),
    }, signal);
    if (!isActive(run)) return;
    if (!Array.isArray(result?.normalizedEvents)) {
      throw new Error('未收到有效的推理结果');
    }
    const inWarmupWindow = monitor.value.durationMinutes < 1;
    const normalizedEvents = result.normalizedEvents.filter(event => {
      if (!event?.eventCode) return false;
      return !inWarmupWindow || !warmupFatigueCodes.has(event.eventCode);
    });
    const writes = await Promise.allSettled(
      normalizedEvents.map(event => ingestAlgorithmEvent({
        sessionId: run.id,
        eventCode: event.eventCode!,
        confidence: event.confidence ?? 93,
        durationSeconds: 3,
        dangerLevel: event.dangerLevel,
        remark: event.remark,
        timestamp,
      }, signal))
    );

    if (!isActive(run)) return;
    realtimeStatus.value = writes.some(write => write.status === 'rejected')
      ? '部分违规记录未能上传，请检查网络'
      : '实时推理进行中';
    const alert = pickAlertFromInference({ ...result, normalizedEvents });
    if (!alert) return;
    playAlert(alert.type, alert.voiceText, alert.level, {
      eventCode: alert.eventCode,
      confidence: alert.confidence,
      description: alert.rawLabel || alert.remark,
      audioUrl: alert.audioUrl,
    });
  } catch {
    if (isActive(run)) realtimeStatus.value = '本次识别失败，下一次采样时重试';
  } finally {
    run.inferring = false;
  }
};

const startInferenceLoop = (run: MonitorRun) => {
  stopInferenceLoop();
  inferTimer = window.setInterval(() => {
    void captureAndInfer(run);
  }, INFERENCE_INTERVAL_MS);
};

const stopInferenceLoop = () => {
  if (inferTimer) {
    window.clearInterval(inferTimer);
    inferTimer = null;
  }
};

const startMonitorPolling = (run: MonitorRun) => {
  stopMonitorPolling();
  monitorPollTimer = window.setInterval(() => {
    void syncMonitorState(run);
  }, 4000);
};

const stopMonitorPolling = () => {
  if (monitorPollTimer) {
    window.clearInterval(monitorPollTimer);
    monitorPollTimer = null;
  }
};

const startLocalRecording = () => {
  recordedChunks.value = [];
  mediaRecorder.value = null;
};

const withTimeout = async <T>(promise: Promise<T>, timeoutMs = 1500) => {
  return await Promise.race<T | undefined>([
    promise,
    new Promise<undefined>((resolve) => window.setTimeout(() => resolve(undefined), timeoutMs)),
  ]);
};

const runMaybeAsync = async (task: () => unknown, timeoutMs = 1500) => {
  try {
    const result = task();
    if (result && typeof (result as Promise<unknown>).then === 'function') {
      await withTimeout(Promise.resolve(result as Promise<unknown>).catch(() => undefined), timeoutMs);
    }
  } catch {
    // ignore sdk shutdown errors
  }
};

const stopAndUploadRecording = async (_targetSessionId?: string) => {
  recordedChunks.value = [];
  mediaRecorder.value = null;
};

const startTrtcPublish = async (run: MonitorRun) => {
  if (!isActive(run)) return;
  const session = trtcSession.value;
  if (!session?.sdkAppId || !session.userId || !session.userSig || !session.roomId) {
    videoStatus.value = '未配置 TRTC，当前仅进行抽帧识别';
    return;
  }
  videoStatus.value = '正在连接 TRTC 房间';
  try {
    const client = TRTC.createClient({
      mode: 'live',
      sdkAppId: Number(session.sdkAppId),
      userId: session.userId,
      userSig: session.userSig,
    });
    run.client = client;
    client.on('error', () => {
      if (isActive(run)) videoStatus.value = 'TRTC 连接异常，请检查网络及应用配置';
    });
    await client.join({ roomId: Number(session.roomId), role: 'anchor' });
    if (!isActive(run)) {
      await runMaybeAsync(() => client.leave());
      return;
    }
    // 只申请一次手机摄像头。推流和本地抽帧共享同一个传感器，分别释放轨道。
    const source = mediaStream.value?.getVideoTracks()[0];
    if (!source || source.readyState !== 'live') throw new Error('摄像头已停止');
    run.videoTrack = source.clone();
    const stream = TRTC.createStream({ userId: session.userId, videoSource: run.videoTrack });
    run.publication = stream;
    await stream.initialize();
    if (!isActive(run)) return;
    await client.publish(stream);
    if (isActive(run)) videoStatus.value = 'TRTC 已发布，监管员可查看实时画面';
  } catch (error) {
    if (!isActive(run)) return;
    const code = (error as { code?: number } | null)?.code;
    videoStatus.value = 'TRTC 视频发布失败' + (typeof code === 'number' ? '（' + code + '）' : '') + '，继续抽帧识别';
    run.videoTrack?.stop();
    const { publication, client } = run;
    run.publication = undefined;
    run.client = undefined;
    await runMaybeAsync(() => publication?.close());
    await runMaybeAsync(() => client?.leave());
  }
};

const startCamera = async () => {
  if (mediaStream.value || starting.value || stopping.value) return;
  const version = ++lifecycle;
  starting.value = true;
  
  activateSpeech();
  
  try {
    if (window.isSecureContext === false) {
      throw new Error('摄像头需要安全连接。请在本机使用 localhost 或 127.0.0.1，在手机上使用受信任的 HTTPS 地址。');
    }
    if (!navigator.mediaDevices?.getUserMedia) {
      throw new Error('当前浏览器不支持摄像头访问，请在手机系统浏览器（如 Safari 或 Chrome）中打开本页。');
    }
    const stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: 'user' }, audio: false });
    if (version !== lifecycle) {
      stream.getTracks().forEach(track => track.stop());
      return;
    }
    mediaStream.value = stream;
    cameraReady.value = true;
    cameraError.value = '';
    await bindStreamToVideo(stream);
    if (version !== lifecycle) return;

    const session = await startRealtimeSession();
    if (version !== lifecycle) return;
    const run = beginRun(session);
    realtimeStatus.value = '实时会话进行中';
    startDuration();
    startHeartbeat(run);
    startInferenceLoop(run);
    startMonitorPolling(run);
    startLocalRecording();
    void syncMonitorState(run);
    await startTrtcPublish(run);
  } catch (error) {
    if (version !== lifecycle) return;
    const rawMessage = error instanceof Error ? error.message : '摄像头启动失败';
    const message = (error instanceof Error && error.name === 'NotAllowedError') || /not allowed by the user agent|permission denied|denied permission/i.test(rawMessage)
      ? '请在手机设置中允许浏览器使用相机，并在这个网站的权限中允许摄像头。'
      : rawMessage;
    cameraError.value = message;
    realtimeStatus.value = `启动失败：${message}`;
    window.alert(message);
    if (!running.value) {
      mediaStream.value?.getTracks().forEach(track => track.stop());
      mediaStream.value = null;
      cameraReady.value = false;
      if (videoRef.value) {
        videoRef.value.pause();
        videoRef.value.srcObject = null;
      }
    }
  } finally {
    if (version === lifecycle) starting.value = false;
  }
};

const stopCamera = async () => {
  if (stopping.value) return;
  stopping.value = true;
  ++lifecycle;
  starting.value = false;
  const run = activeRun;
  run?.controller.abort();
  activeRun = null;
  if (alertTimer) window.clearTimeout(alertTimer);
  alertTimer = null;
  showAlertModal.value = false;
  alertCooldownMap.clear();
  monitor.value = emptyMonitor();
  window.speechSynthesis?.cancel();

  const currentSessionId = sessionId.value;
  const currentClient = run?.client;
  const currentLocalStream = run?.publication;
  const currentMediaStream = mediaStream.value;

  stopInferenceLoop();
  stopHeartbeat();
  stopDuration();
  stopMonitorPolling();

  running.value = false;
  cameraReady.value = false;
  cameraError.value = '';
  realtimeStatus.value = '正在结束行程...';
  sessionId.value = '';
  trtcSession.value = null;
  videoStatus.value = '';
  run?.videoTrack?.stop();
  currentMediaStream?.getTracks().forEach(track => track.stop());
  mediaStream.value = null;

  if (videoRef.value) {
    videoRef.value.pause();
    videoRef.value.srcObject = null;
  }

  void (async () => {
    try {
      const recorderTask = stopAndUploadRecording(currentSessionId).catch(() => undefined);

      if (currentClient && currentLocalStream) {
        realtimeStatus.value = '正在停止本地视频推流...';
        await runMaybeAsync(() => currentClient.unpublish(currentLocalStream));
        await runMaybeAsync(() => currentLocalStream.close());
      } else if (currentLocalStream) {
        realtimeStatus.value = '正在关闭本地视频流...';
        await runMaybeAsync(() => currentLocalStream.close());
      }
      if (currentClient) {
        realtimeStatus.value = '正在退出 TRTC 房间...';
        await runMaybeAsync(() => currentClient.leave());
        const destroyFn = (currentClient as any).destroy;
        if (typeof destroyFn === 'function') {
          realtimeStatus.value = '正在释放 TRTC 实例...';
          await runMaybeAsync(() => destroyFn.call(currentClient));
        }
      }

      await recorderTask;

      if (currentSessionId) {
        realtimeStatus.value = '正在结束行程...';
        try {
          await stopRealtimeSession({ sessionId: currentSessionId });
        } catch {
          realtimeStatus.value = '摄像头已关闭，行程结束未确认。请恢复网络后刷新本页检查行程。';
          return;
        }
      }
      realtimeStatus.value = '未连接';
    } finally {
      stopping.value = false;
    }
  })();
};

const toggleMonitor = async () => {
  if (running.value) await stopCamera();
  else await startCamera();
};

onMounted(async () => {
  const version = lifecycle;
  const current = await getCurrentRealtimeSession().catch((error) => {
    if (version === lifecycle) {
      realtimeStatus.value = `会话检查失败：${error instanceof Error ? error.message : 'unknown error'}`;
    }
    return null;
  });
  if (current && version === lifecycle) {
    const run = beginRun(current);
    realtimeStatus.value = '检测到已有实时会话，请重新授权摄像头后继续或直接结束行程';
    await syncMonitorState(run);
    if (isActive(run)) startMonitorPolling(run);
  }
});

onBeforeUnmount(() => {
  void stopCamera();
});
</script>

<style scoped src="./styles/monitor.css"></style>
