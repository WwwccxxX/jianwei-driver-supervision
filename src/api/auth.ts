import api from './http';
import type {
  AdminApplyListItem,
  AdminApplyResponseData,
  AdminApplySubmitPayload,
  ApiResponse,
  LoginResponseData,
  LoginUserInfo,
  ReviewAdminApplyPayload,
} from './types';

export async function sendAdminApplyVerifyCode(payload: { email: string }) {
  const { data } = await api.post<ApiResponse<null>>('/api/auth/apply/verify-code', payload);
  return data;
}

export async function login(payload: { account: string; password: string }) {
  const { data } = await api.post<ApiResponse<LoginResponseData>>('/api/auth/login', payload);
  if (data.code !== 200 || !data.data) {
    throw new Error(data.message || '登录失败');
  }
  return data.data;
}

export async function submitAdminApply(payload: AdminApplySubmitPayload) {
  const { data } = await api.post<ApiResponse<AdminApplyResponseData>>('/api/auth/apply', payload);
  return data.data;
}

export async function getAdminApplies(status?: number) {
  const { data } = await api.get<ApiResponse<AdminApplyListItem[]>>('/api/auth/applies', {
    params: status === undefined ? undefined : { status },
  });
  return data.data;
}

export async function reviewAdminApply(id: number, payload: ReviewAdminApplyPayload) {
  await api.post<ApiResponse<null>>(`/api/auth/applies/${id}/review`, payload);
}

export async function getCurrentUser() {
  const { data } = await api.get<ApiResponse<LoginUserInfo>>('/api/auth/me');
  return data.data;
}

export async function logout() {
  await api.post('/api/auth/logout');
}
