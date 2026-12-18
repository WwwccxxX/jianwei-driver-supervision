<template>
  <div class="login-page">
    <div class="bg-orb orb-left"></div>
    <div class="bg-orb orb-right"></div>

    <div class="hero-shell">
      <div class="text-6xl font-kaiti ">见微</div>
      <div class="brand-subtitle">洞察秋毫 · 安行千里</div>
    </div>

    <div class="login-card">
      <div class="card-badge  mb-4">驾驶员登录</div>

      <label class="field-label">登录账号 / 邮箱</label>
      <input v-model="employeeId" class="input" placeholder="请输入用户名或邮箱" />

      <label class="field-label">访问密码</label>
      <input v-model="password" class="input" type="password" placeholder="请输入登录密码" />

      <button class="primary-btn" :disabled="loading" @click="onLogin">{{ loading ? '进入中...' : '进入系统' }}</button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { driverLogin } from '@/src/api/h5-driver';

const router = useRouter();
const employeeId = ref('');
const password = ref('');
const loading = ref(false);

const onLogin = async () => {
  loading.value = true;
  localStorage.removeItem('jw_token');
  localStorage.removeItem('jw_user');
  try {
    const res = await driverLogin({ account: employeeId.value, password: password.value });
    localStorage.setItem('jw_token', res.token);
    localStorage.setItem('jw_user', JSON.stringify(res.userInfo || null));
    router.replace('/h5/home');
  } catch (error) {
    window.alert(error instanceof Error ? error.message : '登录失败');
  } finally {
    loading.value = false;
  }
};
</script>

<style scoped>
.login-page { min-height: 100vh; padding: 68px 18px 28px; background: linear-gradient(180deg, #e7f1ff 0%, #f4f8ff 46%, #ffffff 100%); box-sizing: border-box; position: relative; overflow: hidden; }
.bg-orb { position: absolute; border-radius: 999px; filter: blur(18px); opacity: 0.55; }
.orb-left { width: 180px; height: 180px; left: -52px; top: 86px; background: rgba(96, 165, 250, 0.24); }
.orb-right { width: 210px; height: 210px; right: -65px; top: -20px; background: rgba(59, 130, 246, 0.18); }
.hero-shell { display: flex; flex-direction: column; align-items: center; text-align: center; margin-bottom: 24px; position: relative; z-index: 1; }
.brand-mark { font-size: 48px; font-weight: 700; color: #0f172a; letter-spacing: 4px; font-family: 'BiauKai', 'STKaiti', 'KaiTi', serif; }
.brand-subtitle { margin-top: 10px; color: #475569; font-size: 13px; letter-spacing: 2px; font-family: 'BiauKai', 'STKaiti', 'KaiTi', serif; }
.hero-copy { margin-top: 14px; padding: 8px 14px; border-radius: 999px; background: rgba(255,255,255,0.7); box-shadow: inset 0 0 0 1px rgba(96, 165, 250, 0.18); color: #2563eb; font-size: 12px; font-weight: 700; }
.login-card { border-radius: 26px; box-shadow: 0 20px 45px rgba(59, 130, 246, 0.14); background: rgba(255,255,255,0.92); backdrop-filter: blur(16px); padding: 22px 18px 20px; max-width: 420px; margin: 0 auto; position: relative; z-index: 1; border: 1px solid rgba(191, 219, 254, 0.75); }
.card-badge { display: inline-flex; padding: 6px 10px; border-radius: 999px; background: #eff6ff; color: #2563eb; font-size: 10px; font-weight: 700; letter-spacing: 1.6px; }
.section-title { margin-top: 14px; font-size: 24px; font-weight: 700; color: #0f172a; }
.hint { margin: 10px 0 18px; color: #64748b; font-size: 13px; line-height: 1.8; }
.field-label { display: block; margin-bottom: 8px; color: #334155; font-size: 11px; font-weight: 700; letter-spacing: 1px; }
.input { width: 100%; box-sizing: border-box; background: linear-gradient(180deg, #f8fbff 0%, #f1f6ff 100%); border-radius: 16px; padding: 15px 14px; margin-bottom: 14px; border: 1px solid #dbeafe; color: #0f172a; box-shadow: inset 0 1px 0 rgba(255,255,255,0.9); }
.input:focus { outline: none; border-color: #60a5fa; box-shadow: 0 0 0 3px rgba(96,165,250,0.16); }
.quick-tip { margin: 4px 0 16px; color: #94a3b8; font-size: 12px; }
.primary-btn { width: 100%; margin-top: 6px; border: 0; border-radius: 16px; padding: 14px 16px; background: linear-gradient(135deg, #2563eb 0%, #3b82f6 55%, #60a5fa 100%); color: #fff; font-weight: 700; box-shadow: 0 10px 22px rgba(37, 99, 235, 0.28); }
.primary-btn:disabled { opacity: 0.72; }
</style>
