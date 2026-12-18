import { computed, ref } from 'vue';
import type { LoginUserInfo } from '../api/types';

export function readCachedUser(): LoginUserInfo | null {
  try {
    return JSON.parse(localStorage.getItem('jw_user') || 'null');
  } catch {
    // 旧版在服务返回非预期内容时可能写入字符串 "undefined"。
    localStorage.removeItem('jw_user');
    return null;
  }
}

const token = ref<string>(localStorage.getItem('jw_token') || '');
const currentUser = ref<LoginUserInfo | null>(readCachedUser());

export function useAuth() {
  const isLoggedIn = computed(() => !!token.value);

  const setAuth = (newToken: string, user: LoginUserInfo) => {
    token.value = newToken;
    currentUser.value = user;
    localStorage.setItem('jw_token', newToken);
    localStorage.setItem('jw_user', JSON.stringify(user));
  };

  const clearAuth = () => {
    token.value = '';
    currentUser.value = null;
    localStorage.removeItem('jw_token');
    localStorage.removeItem('jw_user');
  };

  return {
    token,
    currentUser,
    isLoggedIn,
    setAuth,
    clearAuth,
  };
}
