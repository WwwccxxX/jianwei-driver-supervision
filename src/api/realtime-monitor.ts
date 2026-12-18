import api from './http';

export type DriverRealtimeSession = {
  sessionId: string;
  roomId: number;
  userId: string;
  userSig: string;
  sdkAppId: number;
  role: string;
  status: string;
  startTime: string;
  driverId?: number;
  driverUserId?: number;
  score?: number;
  driverName: string;
  vehiclePlate: string;
  note: string;
  currentViolation?: string | null;
  currentViolationLevel?: string | null;
};

export type DriverRealtimeDetail = {
  session: DriverRealtimeSession;
  safetyScore: number;
  currentStatus: string;
  currentAlertType: string | null;
  currentAlertText: string | null;
  recentEvents: Array<{
    violationId: number;
    label: string;
    eventCode: string | null;
    level: string;
    confidence: number;
    time: string;
    durationSeconds: number;
    description: string;
  }>;
};

export type RealtimeInferPayload = {
  imageBase64: string;
  sessionId?: string;
  timestamp?: number;
  continuousDriveHours?: number;
};

export type RealtimeInferResult = {
  violationSummary?: {
    overallLevel?: string;
    severeCount?: number;
    mildCount?: number;
    fatigueCount?: number;
    distractionCount?: number;
    emotionCount?: number;
  };
  normalizedEvents?: Array<{
    eventCode?: string;
    category?: string;
    level?: string;
    dangerLevel?: number;
    confidence?: number;
    rawType?: string;
    rawLabel?: string;
    remark?: string;
  }>;
  violations?: Array<{
    category?: string;
    type?: string;
    label?: string;
    level?: string;
    status?: string;
    confidence?: number;
    remark?: string;
    audioUrl?: string;
  }>;
  message?: string;
};

export type AlgorithmEventIngestPayload = {
  sessionId: string;
  eventCode: string;
  rawDetection?: string;
  emotionLabel?: number;
  startTime?: string;
  endTime?: string;
  durationSeconds?: number;
  confidence?: number;
  dangerLevel?: number;
  remark?: string;
  timestamp: number;
};

type ApiResponse<T> = {
  code: number;
  message: string;
  data: T;
};

async function unwrap<T>(promise: Promise<{ data: ApiResponse<T> }>) {
  const { data } = await promise;
  if (data.code !== 200) {
    throw new Error(data.message || '请求失败');
  }
  return data.data;
}

export async function startRealtimeSession() {
  return unwrap(api.post<ApiResponse<DriverRealtimeSession>>('/api/driver/realtime/start'));
}

export async function getCurrentRealtimeSession() {
  return unwrap(api.get<ApiResponse<DriverRealtimeSession | null>>('/api/driver/realtime/current'));
}

export async function heartbeatRealtimeSession(payload: { sessionId: string; networkStatus?: string; pushing?: boolean }, signal?: AbortSignal) {
  return unwrap(api.post<ApiResponse<DriverRealtimeSession>>('/api/driver/realtime/heartbeat', payload, { signal }));
}

export async function stopRealtimeSession(payload: { sessionId: string }) {
  return unwrap(api.post<ApiResponse<null>>('/api/driver/realtime/stop', payload));
}

export async function inferRealtimeFrame(payload: RealtimeInferPayload, signal?: AbortSignal) {
  return unwrap(api.post<ApiResponse<RealtimeInferResult>>('/api/realtime-monitor/infer-frame', payload, { signal }));
}

export async function ingestAlgorithmEvent(payload: AlgorithmEventIngestPayload, signal?: AbortSignal) {
  return unwrap(api.post<ApiResponse<Record<string, unknown>>>('/api/realtime-monitor/events/ingest', payload, { signal }));
}

export async function fetchRealtimeSessions() {
  return unwrap(api.get<ApiResponse<DriverRealtimeSession[]>>('/api/realtime-monitor/sessions'));
}

export async function fetchRealtimeViewerSession(driverId: number) {
  return unwrap(api.get<ApiResponse<DriverRealtimeSession>>(`/api/realtime-monitor/sessions/${driverId}/viewer`));
}

export async function fetchRealtimeDetail(driverId: number) {
  return unwrap(api.get<ApiResponse<DriverRealtimeDetail>>(`/api/realtime-monitor/sessions/${driverId}/detail`));
}

export type DriverCurrentMonitor = {
  tripStatus: string;
  online: boolean;
  tripId?: string;
  startedAt?: string;
  durationMinutes?: number;
  safetyScore?: number;
  currentAlert?: {
    id: string;
    type: string;
    level: string;
    voiceText: string;
    time?: string;
    durationSeconds?: number;
    confidence?: number;
    violationType?: number;
    eventCode?: string;
    description?: string;
  } | null;
  violations: Array<{
    id: string;
    type: string;
    level: string;
    voiceText: string;
    time?: string;
    durationSeconds?: number;
    confidence?: number;
    violationType?: number;
    eventCode?: string;
    description?: string;
  }>;
};

export async function fetchDriverCurrentMonitor(signal?: AbortSignal) {
  return unwrap(api.get<ApiResponse<DriverCurrentMonitor>>('/api/driver/monitor/current', { signal }));
}
