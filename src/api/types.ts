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
