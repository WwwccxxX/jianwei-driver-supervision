export interface LoginUserInfo {
  id: number;
  username: string;
  realName: string;
  email: string;
  phone?: string;
  role: number;
  avatarUrl?: string | null;
  isOnline?: boolean;
}

export interface LoginResponseData {
  token: string;
  userInfo: LoginUserInfo;
}

export interface AdminApplySubmitPayload {
  contactName: string;
  companyName?: string;
  email: string;
  username?: string;
  password?: string;
  purpose: string;
  verifyCode?: string;
}

export interface AdminApplyResponseData {
  applyId: number;
  status: string;
  message: string;
  suggestedUsername: string;
}

export interface AdminApplyListItem {
  id: number;
  contactName: string;
  companyName?: string | null;
  email: string;
  username: string;
  purpose: string;
  applyStatus: number;
  reviewReason?: string | null;
  createTime?: string | null;
}

export interface ReviewAdminApplyPayload {
  status: number;
  reason?: string;
}

export interface ApiResponse<T> {
  code: number;
  message: string;
  data: T;
}

export interface PageResponse<T> {
  list: T[];
  total: number;
  page: number;
  pageSize: number;
}

export interface UserAuditItem {
  id: number;
  code: string;
  name: string;
  email: string;
  phone: string;
  type: 'admin' | 'driver';
  status: 'active' | 'disabled';
  region: string;
  company: string;
  points: number;
  lastActive: string;
  joinDate: string;
  isOnline?: boolean;
}

export interface ViolationManageItem {
  id: string;
  driver: string;
  plate: string;
  type: string;
  level: 'low' | 'medium' | 'high' | 'critical';
  time: string;
  duration: string;
  status: 'active' | 'revoked' | 'pending_cancellation';
  thumbnail: string;
  confidence: number;
  tripId: string;
  location?: string;
  description?: string;
  appealId?: number | null;
  appealReason?: string;
  appealSubmitTime?: string;
  videoUrl?: string;
  videoStartTime?: string;
  videoEndTime?: string;
  clipStartOffsetSeconds?: number;
  clipEndOffsetSeconds?: number;
}

export interface ViolationPlaybackData {
  violationId: number;
  sessionId: number;
  tripId: string;
  videoUrl: string;
  videoStartTime?: string | null;
  videoEndTime?: string | null;
  videoDurationSeconds?: number | null;
  violationStartTime?: string | null;
  violationEndTime?: string | null;
  clipStartOffsetSeconds?: number | null;
  clipEndOffsetSeconds?: number | null;
  clipDurationSeconds?: number | null;
}

export interface ViolationClipExportData {
  violationId: number;
  clipUrl: string;
  fileName: string;
  clipDurationSeconds: number;
}

export interface ViolationRankingItem {
  name: string;
  count: number;
}

export interface ViolationStatsData {
  day: number;
  month: number;
  year: number;
  pending: number;
  ranking: ViolationRankingItem[];
}

export interface SmartNewsLink {
  title: string;
  url: string;
  source: string;
  date: string;
}

export interface SmartNewsData {
  mode?: 'news' | 'qa';
  summary: string;
  detail: string;
  answer?: string;
  resolvedQuery?: string;
  triggeredByDefaultInput?: boolean;
  links: SmartNewsLink[];
}

export interface ThresholdConfigData {
  eyeClosureWarning: number;
  eyeClosureFatigue: number;
  blinkNormalMin: number;
  blinkNormalMax: number;
  perclosNormal: number;
  perclosWarning: number;
  perclosFatigue: number;
  yawnFatigue: number;
  yawnSevere: number;
  nodPitchDiff: number;
  nodDuration: number;
  nodFrequency: number;
  headForwardPitchDiff: number;
  headForwardDuration: number;
  tiltRollDiff: number;
  tiltDuration: number;
  distractionThresholdMild: number;
  distractionThresholdSevere: number;
  emotionDurationThreshold: number;
  enableFatigueRecognition: boolean;
  enableEmotionRecognition: boolean;
  enableBehaviorRecognition: boolean;
  calibrationPeriod: number;
}

export interface SystemSettingsData {
  name: string;
  role: string;
  id: string;
  email: string;
  phone: string;
  joinDate: string;
  enterprise: string;
  lastLogin: string;
  avatar: string;
  thresholds: ThresholdConfigData;
}

export interface SecurityReportOverviewData {
  published: number;
  unread: number;
  unreadDrivers: { id: string; name: string; time: string; risk: string; avatar: string }[];
}
