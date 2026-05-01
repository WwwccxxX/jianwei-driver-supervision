export interface LoginUserInfo {
  id: number;
  username: string;
  realName: string;
  email: string;
  phone?: string;
  role: number;
  avatarUrl?: string | null;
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
