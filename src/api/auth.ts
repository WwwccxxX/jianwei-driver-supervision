import api from './http';
import type {
  AdminApplyListItem,
  AdminApplyResponseData,
  AdminApplySubmitPayload,
  ApiResponse,
  LoginResponseData,
  LoginUserInfo,
  ReviewAdminApplyPayload,
  UserAuditItem,
  PageResponse,
} from './types';

// The server may return HTTP 200 with a rejected operation in the JSON body.
function checkAuthResult(result: ApiResponse<unknown>) {
  if (result?.code === 200) return;
  if (result?.code >= 400 && result.code < 500 && result.message) {
    throw new Error(result.message);
  }
  throw new Error('账号服务暂时不可用，请稍后重试');
}

export function authErrorMessage(error: any, fallback: string) {
  if (!error?.isAxiosError) return error?.message || fallback;
  if (!error.response) return '无法连接账号服务，请检查网络和后端是否已启动';
  if (error.response.status >= 500) return '账号服务暂时不可用，请稍后重试';
  return error.response.data?.message || fallback;
}

export async function sendAdminApplyVerifyCode(payload: { email: string }) {
  const { data } = await api.post<ApiResponse<null>>('/api/auth/apply/verify-code', payload);
  checkAuthResult(data);
  return data;
}

export async function login(payload: { account: string; password: string }) {
  const { data } = await api.post<ApiResponse<LoginResponseData>>('/api/auth/login', payload);
  checkAuthResult(data);
  if (!data.data?.token || !data.data.userInfo) throw new Error('登录信息不完整，请重试');
  return data.data;
}

export async function submitAdminApply(payload: AdminApplySubmitPayload) {
  const { data } = await api.post<ApiResponse<AdminApplyResponseData>>('/api/auth/apply', payload);
  checkAuthResult(data);
  if (!data.data) throw new Error('未收到申请结果，请稍后查询申请状态');
  return data.data;
}

export async function getAdminApplies(status?: number) {
  const { data } = await api.get<ApiResponse<AdminApplyListItem[]>>('/api/auth/applies', {
    params: status === undefined ? undefined : { status },
  });
  checkAuthResult(data);
  if (!Array.isArray(data.data)) throw new Error('申请列表加载失败');
  return data.data;
}

export async function reviewAdminApply(id: number, payload: ReviewAdminApplyPayload) {
  const { data } = await api.post<ApiResponse<null>>(`/api/auth/applies/${id}/review`, payload);
  checkAuthResult(data);
}

export async function getCurrentUser() {
  const { data } = await api.get<ApiResponse<LoginUserInfo>>('/api/auth/me');
  checkAuthResult(data);
  if (!data.data?.id || !data.data.role) throw new Error('登录信息已失效，请重新登录');
  return data.data;
}

export async function updateCurrentUser(payload: { realName?: string; email?: string; phone?: string; avatarUrl?: string }) {
  await api.put('/api/auth/me', payload);
}

export async function changePassword(payload: { oldPassword: string; newPassword: string }) {
  await api.post('/api/auth/change-password', payload);
}

export async function logout() {
  await api.post('/api/auth/logout');
}

export async function fetchSuperAdminPartners(params?: { keyword?: string; page?: number; pageSize?: number }) {
  const [adminsRes, applies] = await Promise.all([
    api.get<ApiResponse<PageResponse<UserAuditItem>>>('/api/admin/users', { params: { role: 'admin', page: params?.page ?? 1, pageSize: params?.pageSize ?? 200 } }),
    getAdminApplies(),
  ]);
  const admins = adminsRes.data.data?.list || [];
  const companyMap = new Map<string, { name: string; admins: number; drivers: number; trips: number; durationText: string; status: string }>();
  const appliedCompanies = applies.map(item => item.companyName).filter(Boolean) as string[];

  admins.forEach((item) => {
    const company = item.company || '未分配企业';
    const current = companyMap.get(company) || { name: company, admins: 0, drivers: 0, trips: 0, durationText: item.joinDate || '-', status: item.status === 'disabled' ? '禁用' : '正常' };
    current.admins += 1;
    current.status = item.status === 'disabled' ? '禁用' : current.status;
    if (item.joinDate && (current.durationText === '-' || item.joinDate < current.durationText)) current.durationText = item.joinDate;
    companyMap.set(company, current);
  });

  appliedCompanies.forEach((company) => {
    if (!companyMap.has(company)) {
      companyMap.set(company, { name: company, admins: 0, drivers: 0, trips: 0, durationText: '-', status: '待开通' });
    }
  });

  const keyword = params?.keyword?.trim();
  return Array.from(companyMap.values()).filter(item => !keyword || item.name.includes(keyword));
}
