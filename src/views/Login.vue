<script setup lang="ts">
import { ref } from 'vue';
import { useRouter } from 'vue-router';
import { Motion, Presence } from '@motionone/vue';
import { ArrowLeft, User, Lock, ArrowRight, Eye, EyeOff } from 'lucide-vue-next';
import LoginCharacters from '../components/LoginCharacters.vue';
import { login } from '../api/auth';
import { useAuth } from '../composables/useAuth';

const router = useRouter();
const { setAuth } = useAuth();
const account = ref('admin@example.com');
const password = ref('111');
const showPassword = ref(false);
const isTyping = ref(false);
const isPasswordFocused = ref(false);
const isLoginError = ref(false);
const errorMessage = ref('');
const isSubmitting = ref(false);

const goBack = () => {
  router.push('/');
};

const handleLogin = async () => {
  if (!account.value || !password.value) {
    triggerError('请输入完整的登录信息');
    return;
  }
  const btn = document.querySelector('.btn-login') as HTMLButtonElement;
  if (btn) btn.disabled = true;
  isSubmitting.value = true;
  errorMessage.value = '';
  try {
    const result = await login({ account: account.value, password: password.value });
    setAuth(result.token, result.userInfo);
    if (result.userInfo.role === 3) {
      router.push('/driver');
    } else if (result.userInfo.role === 1) {
      router.push('/super-admin');
    } else {
      router.push('/admin');
    }
  } catch (error: any) {
    triggerError(error?.response?.data?.message || error?.message || '登录失败，请重试');
  } finally {
    if (btn) btn.disabled = false;
    isSubmitting.value = false;
  }
};

const triggerError = (msg: string) => {
  errorMessage.value = msg;
  isLoginError.value = true;
  isPasswordFocused.value = false;
  setTimeout(() => {
    isLoginError.value = false;
  }, 2500);
};

const togglePassword = () => {
  showPassword.value = !showPassword.value;
};

const goToApply = () => {
  router.push({ path: '/', hash: '#apply' });
};
</script>

<template>
  <div class="relative min-h-screen flex items-center justify-center px-6 overflow-hidden bg-[#1a1a2e]">
    <div class="fixed inset-0 z-0">
      <div class="absolute top-1/4 left-1/4 w-[500px] h-[500px] bg-white/[0.02] rounded-full blur-[120px]" />
      <div class="absolute bottom-1/4 right-1/4 w-[500px] h-[500px] bg-white/[0.01] rounded-full blur-[120px]" />
    </div>

    <div class="fixed left-0 bottom-0 hidden xl:block z-10 opacity-40 hover:opacity-100 transition-opacity duration-500">
      <LoginCharacters 
        :is-typing="isTyping"
        :is-password-focused="isPasswordFocused"
        :show-password="showPassword"
        :is-login-error="isLoginError"
      />
    </div>

    <div class="fixed right-0 bottom-0 hidden xl:block z-10 opacity-40 hover:opacity-100 transition-opacity duration-500 scale-x-[-1]">
      <LoginCharacters 
        :is-typing="isTyping"
        :is-password-focused="isPasswordFocused"
        :show-password="showPassword"
        :is-login-error="isLoginError"
        :mirrored="true"
      />
    </div>

    <Motion 
      @click="goBack"
      :initial="{ opacity: 0, x: -20 }"
      :animate="{ opacity: 1, x: 0 }"
      class="fixed top-12 left-12 flex items-center gap-3 text-muted-foreground hover:text-white transition-colors z-20 group cursor-pointer"
    >
      <ArrowLeft :size="20" class="group-hover:-translate-x-1 transition-transform" />
      <span class="text-sm font-medium tracking-widest uppercase opacity-60">返回首页</span>
    </Motion>

    <Motion 
      :initial="{ opacity: 0, y: 40 }"
      :animate="{ opacity: 1, y: 0 }"
      :transition="{ duration: 1, easing: [0.16, 1, 0.3, 1] }"
      class="relative z-20 w-full max-w-md liquid-glass p-12 rounded-[3rem] border border-white/10 shadow-2xl bg-white/[0.01]"
    >
      <div class="text-center mb-12">
        <h1 class="text-4xl font-kaiti mb-4">见微 · 登录</h1>
        <p class="text-xs uppercase tracking-[0.4em] opacity-30 font-chinese">洞察秋毫 · 安行千里</p>
      </div>

      <form class="space-y-8" @submit.prevent="handleLogin">
        <div class="space-y-2">
          <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1" :class="{ 'text-red-400': isLoginError }">登录账号 / 邮箱</label>
          <div class="relative group">
            <User :size="16" class="absolute left-5 top-1/2 -translate-y-1/2 opacity-20 group-focus-within:opacity-60 transition-opacity" />
            <input 
              v-model="account"
              type="text" 
              placeholder="请输入登录账号或邮箱"
              @focus="isTyping = true"
              @blur="isTyping = false"
              class="w-full bg-white/[0.03] border border-white/10 rounded-2xl pl-14 pr-6 py-4 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
              :class="{ 'border-red-500/50': isLoginError }"
            />
          </div>
        </div>

        <div class="space-y-2">
          <div class="flex justify-between items-center px-1">
            <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold" :class="{ 'text-red-400': isLoginError }">访问密码</label>
            <a href="#" class="text-[10px] uppercase tracking-[0.2em] opacity-20 hover:opacity-60 transition-opacity">忘记密码?</a>
          </div>
          <div class="relative group">
            <Lock :size="16" class="absolute left-5 top-1/2 -translate-y-1/2 opacity-20 group-focus-within:opacity-60 transition-opacity" />
            <input 
              v-model="password"
              :type="showPassword ? 'text' : 'password'" 
              placeholder="••••••••"
              @focus="isPasswordFocused = true"
              @blur="isPasswordFocused = false"
              class="w-full bg-white/[0.03] border border-white/10 rounded-2xl pl-14 pr-12 py-4 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
              :class="{ 'border-red-500/50': isLoginError }"
            />
            <button 
              type="button" 
              @click="togglePassword"
              class="absolute right-4 top-1/2 -translate-y-1/2 p-1 text-white/20 hover:text-white/60 transition-colors"
            >
              <Eye v-if="!showPassword" :size="18" />
              <EyeOff v-else :size="18" />
            </button>
          </div>
        </div>

        <Presence>
          <div v-if="errorMessage" class="text-[11px] text-red-400 bg-red-400/10 border border-red-400/20 rounded-xl px-4 py-2 text-center">
            {{ errorMessage }}
          </div>
        </Presence>

        <div class="pt-4">
          <button class="btn-login w-full liquid-glass cta-button-glow animate-pulse-glow rounded-full py-6 text-sm font-bold text-foreground hover:scale-[1.02] transition-all interactive font-chinese flex items-center justify-center gap-3 group">
            {{ isSubmitting ? '登录中...' : '进入系统' }} <ArrowRight :size="18" class="group-hover:translate-x-1 transition-transform" />
          </button>
        </div>

        <div class="text-center pt-4">
          <p class="text-[11px] text-muted-foreground opacity-40">
            还没有账号? <a href="#" @click.prevent="goToApply" class="text-white opacity-60 hover:opacity-100 transition-opacity underline underline-offset-4">联系管理员申请</a>
          </p>
        </div>
      </form>
    </Motion>
  </div>
</template>
