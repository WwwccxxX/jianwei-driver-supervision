<script setup lang="ts">
import { ref, onMounted, onUnmounted } from 'vue';
import { useRouter } from 'vue-router';
import { Motion } from '@motionone/vue';
import {
  Eye, Shield, Zap, Globe, Cpu, BarChart3,
  Activity, Smile, AlertTriangle, Phone,
  FileText, Users, Clock, CheckCircle2,
  ArrowRight, CircleCheckBig, CircleX
} from 'lucide-vue-next';
import { authErrorMessage, sendAdminApplyVerifyCode, submitAdminApply } from '../api/auth';

const router = useRouter();
const landingVideo = import.meta.env.JW_HAS_LANDING_VIDEO ? '/videos/LandingVideo.mp4' : undefined;
const isScrolled = ref(false);
const isNavVisible = ref(true);
const activeTag = ref('正常驾驶');
const applyForm = ref({
  contactName: '',
  companyName: '',
  email: '',
  password: '',
  verifyCode: '',
  purpose: '',
});
const applySubmitting = ref(false);
const sendingVerifyCode = ref(false);
const verifyCodeCountdown = ref(0);
const applyError = ref('');
const applySuccess = ref('');
const suggestedUsername = ref('');
const emailTouched = ref(false);

const navLinks = [
  { name: '首页', href: '#top' },
  { name: '演示', href: '#demo' },
  { name: '功能', href: '#services' },
  { name: '关于', href: '#about' },
  { name: '申请', href: '#apply' },
];

let lastScrollY = 0;
let tagInterval: number | undefined;
let verifyCodeTimer: number | undefined;
const handleScroll = () => {
  const currentScrollY = window.scrollY;
  isScrolled.value = currentScrollY > 100;

  if (currentScrollY > lastScrollY && currentScrollY > 200) {
    isNavVisible.value = false;
  } else {
    isNavVisible.value = true;
  }
  lastScrollY = currentScrollY;
};

onMounted(() => {
  window.addEventListener('scroll', handleScroll, { passive: true });

  const tags = ['正常驾驶', '疲劳预警', '分心提醒', '情绪波动'];
  let i = 0;
  tagInterval = window.setInterval(() => {
    activeTag.value = tags[i % tags.length];
    i++;
  }, 3000);
});

onUnmounted(() => {
  window.removeEventListener('scroll', handleScroll);
  if (tagInterval) {
    window.clearInterval(tagInterval);
  }
  if (verifyCodeTimer) {
    window.clearInterval(verifyCodeTimer);
  }
});

const scrollToSection = (href: string) => {
  const targetId = href.replace('#', '');
  const element = document.getElementById(targetId);
  if (element) {
    element.scrollIntoView({ behavior: 'smooth' });
  } else if (href === '#top') {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }
};

const goToLogin = () => {
  router.push('/login');
};

const startVerifyCodeCountdown = () => {
  verifyCodeCountdown.value = 60;
  if (verifyCodeTimer) {
    window.clearInterval(verifyCodeTimer);
  }
  verifyCodeTimer = window.setInterval(() => {
    if (verifyCodeCountdown.value <= 1) {
      verifyCodeCountdown.value = 0;
      if (verifyCodeTimer) {
        window.clearInterval(verifyCodeTimer);
        verifyCodeTimer = undefined;
      }
      return;
    }
    verifyCodeCountdown.value -= 1;
  }, 1000);
};

const isValidEmail = (email: string) => /^(?!\.)(?!.*\.\.)([A-Za-z0-9_+-]+(?:\.[A-Za-z0-9_+-]+)*)@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)*\.[A-Za-z]{2,}$/.test(email);

const emailValue = () => applyForm.value.email.trim().toLowerCase();
const isEmailFilled = () => emailValue().length > 0;
const isEmailValid = () => isValidEmail(emailValue());
const emailHasFeedback = () => emailTouched.value || isEmailFilled();

const handleSendVerifyCode = async () => {
  applyError.value = '';
  applySuccess.value = '';
  emailTouched.value = true;
  const email = emailValue();
  if (!email) {
    applyError.value = '请先填写邮箱';
    return;
  }
  if (!isValidEmail(email)) {
    applyError.value = '请输入正确的邮箱地址';
    return;
  }
  sendingVerifyCode.value = true;
  try {
    const response = await sendAdminApplyVerifyCode({ email });
    applySuccess.value = response.message || '验证码已发送，请注意查收邮箱';
    startVerifyCodeCountdown();
  } catch (error: any) {
    applyError.value = authErrorMessage(error, '验证码发送失败，请稍后重试');
  } finally {
    sendingVerifyCode.value = false;
  }
};

const handleApplySubmit = async () => {
  applyError.value = '';
  applySuccess.value = '';
  suggestedUsername.value = '';
  emailTouched.value = true;
  const email = emailValue();
  if (!applyForm.value.contactName || !email || !applyForm.value.purpose) {
    applyError.value = '请填写姓名、邮箱和需求说明';
    return;
  }
  if (!isValidEmail(email)) {
    applyError.value = '请输入正确的邮箱地址';
    return;
  }
  if (!applyForm.value.verifyCode.trim()) {
    applyError.value = '请输入邮箱验证码';
    return;
  }
  applySubmitting.value = true;
  try {
    const result = await submitAdminApply({
      contactName: applyForm.value.contactName.trim(),
      companyName: applyForm.value.companyName.trim(),
      email,
      password: applyForm.value.password.trim() || undefined,
      verifyCode: applyForm.value.verifyCode.trim() || undefined,
      purpose: applyForm.value.purpose.trim(),
    });
    applySuccess.value = result.message;
    suggestedUsername.value = result.suggestedUsername;
    applyForm.value = { contactName: '', companyName: '', email: '', password: '', verifyCode: '', purpose: '' };
    emailTouched.value = false;
  } catch (error: any) {
    applyError.value = authErrorMessage(error, '申请提交失败，请稍后重试');
  } finally {
    applySubmitting.value = false;
  }
};

const stats = [
  { label: "已监控行程", value: "12,345", icon: Globe },
  { label: "预警处理率", value: "98.5%", icon: CheckCircle2 },
  { label: "平均响应", value: "87ms", icon: Clock },
  { label: "服务企业", value: "32", icon: Users }
];

const features = [
  { icon: Eye, title: "行为识别", desc: "集成 YOLOv8 与 MediaPipe，精准捕捉抽烟、接打电话、闭眼等高危动作。" },
  { icon: Smile, title: "情绪感知", desc: "利用 EfficientFace 模型实时监测驾驶员情绪波动，预防路怒症及极端心理状态。" },
  { icon: FileText, title: "安全评分", desc: "基于多因子加权算法，为每一次行程生成详尽的安全报告与风险画像。" },
  { icon: Phone, title: "实时预警", desc: "毫秒级触发语音、短信或电话干预，构建人、车、云三位一体的防御体系。" }
];
</script>

<template>
  <div class="relative min-h-screen bg-black">
    <!-- Video Background -->
    <div class="fixed inset-0 w-full h-full z-0 overflow-hidden pointer-events-none">
      <video poster="/picture/login.jpg"
        autoPlay
        loop
        muted
        playsInline
        class="w-full h-full object-cover opacity-50"
      >
        <source v-if="landingVideo" :src="landingVideo" type="video/mp4" />
      </video>
      <div class="absolute inset-0 bg-black/40"></div>
    </div>

    <div class="relative z-10">
      <!-- Navbar -->
      <div 
        class="fixed top-0 left-0 right-0 h-4 z-[60]" 
        @mouseenter="isNavVisible = true"
      ></div>
      
      <Motion 
        :initial="false"
        :animate="{ 
          y: isNavVisible ? 0 : -100,
          backgroundColor: isScrolled ? 'rgba(0, 0, 0, 0.6)' : 'transparent',
          backdropFilter: isScrolled ? 'blur(20px)' : 'blur(0px)',
          borderBottom: isScrolled ? '1px solid rgba(255, 255, 255, 0.08)' : '1px solid transparent'
        }"
        @mouseenter="isNavVisible = true"
        class="fixed top-0 left-0 right-0 z-50 flex flex-row justify-between items-center px-12 py-5 w-full transition-all duration-700"
      >
          <div 
            class="text-4xl tracking-tight text-foreground font-kaiti cursor-pointer hover:opacity-80 transition-opacity"
            @click="scrollToSection('#top')"
          >
            见微
          </div>
          
          <div class="hidden md:flex gap-10 items-center">
            <a 
              v-for="link in navLinks"
              :key="link.name"
              :href="link.href" 
              @click.prevent="scrollToSection(link.href)"
              class="text-[13px] tracking-[0.1em] text-muted-foreground hover:text-foreground transition-colors interactive uppercase font-medium"
            >
              {{ link.name }}
            </a>
          </div>
          
          <button 
            @click="goToLogin"
            class="liquid-glass cta-button-glow animate-pulse-glow rounded-full px-7 py-2.5 text-[13px] font-medium text-foreground transition-all interactive"
          >
            开启旅程
          </button>
        </Motion>

        <main>
          <!-- Hero -->
          <section id="top" class="relative z-10 flex flex-col items-center justify-center text-center px-6 min-h-screen">
            <Motion 
              :initial="{ opacity: 0, y: 30 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 1, easing: [0.16, 1, 0.3, 1] }"
            >
              <h1 class="text-5xl sm:text-7xl md:text-8xl leading-[1.3] tracking-[0.15em] max-w-6xl font-artistic drop-shadow-2xl">
                洞察秋毫 <span class="text-white/30 font-light mx-2">·</span> 安行千里
              </h1>
            </Motion>
            
            <Motion 
              :initial="{ opacity: 0, y: 20 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 1, delay: 0.2, easing: [0.16, 1, 0.3, 1] }"
              class="text-muted-foreground text-lg sm:text-xl max-w-2xl mt-12 leading-relaxed font-kaiti opacity-70"
            >
              在纷繁复杂的世界中，我们专注于每一个细微的信号。<br />
              以极致的洞察力，守护每一段跨越千里的征程。
            </Motion>
            
            <Motion 
              :initial="{ opacity: 0, y: 20 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 1, delay: 0.4, easing: [0.16, 1, 0.3, 1] }"
              class="mt-16"
            >
              <button 
                @click="scrollToSection('#demo')"
                class="liquid-glass cta-button-glow animate-pulse-glow rounded-full px-16 py-5 text-sm font-medium text-foreground hover:scale-[1.05] transition-all cursor-pointer interactive font-kaiti"
              >
                探索更多
              </button>
            </Motion>
            
            <Motion 
              :initial="{ opacity: 0 }"
              :animate="{ opacity: 0.3 }"
              :transition="{ delay: 1.5, duration: 2, repeat: Infinity, direction: 'alternate' }"
              class="absolute bottom-12 flex flex-col items-center gap-3"
            >
              <span class="text-[10px] tracking-[0.5em] uppercase font-medium opacity-50">Scroll</span>
              <div class="w-[1px] h-16 bg-gradient-to-b from-white/40 to-transparent"></div>
            </Motion>
          </section>

          <!-- Demo -->
          <section id="demo" class="relative z-10 px-6 py-40 max-w-7xl mx-auto">
            <div class="text-center mb-24">
              <h2 class="text-4xl md:text-6xl font-chinese font-bold mb-6 tracking-tight">实时智能演示</h2>
              <p class="text-muted-foreground font-chinese opacity-60 text-lg max-w-2xl mx-auto leading-relaxed">
                见微知著，毫秒级精准识别驾驶行为，构建全方位的安全防御体系
              </p>
              <div class="w-16 h-[1px] bg-gradient-to-r from-transparent via-white/30 to-transparent mx-auto mt-10"></div>
            </div>
            
            <Motion 
              :initial="{ opacity: 0, scale: 0.95 }"
              :animate="{ opacity: 1, scale: 1 }"
              :transition="{ duration: 1, easing: [0.16, 1, 0.3, 1] }"
              class="grid grid-cols-1 lg:grid-cols-3 gap-10 items-stretch"
            >
              <div class="lg:col-span-2 relative rounded-[2.5rem] overflow-hidden border border-white/10 bg-black/60 shadow-2xl group">
                <video poster="/picture/login.jpg" autoPlay loop muted playsInline class="w-full h-full object-cover opacity-70 group-hover:opacity-90 transition-opacity duration-1000">
                  <source v-if="landingVideo" :src="landingVideo" type="video/mp4" />
                </video>
                
                <div class="absolute inset-0 p-10 flex flex-col justify-between pointer-events-none">
                  <div class="flex justify-between items-start">
                    <Motion 
                      :key="activeTag"
                      :initial="{ opacity: 0, x: -20, filter: 'blur(10px)' }"
                      :animate="{ opacity: 1, x: 0, filter: 'blur(0px)' }"
                      class="bg-white/10 backdrop-blur-xl border border-white/20 px-6 py-3 rounded-2xl flex items-center gap-4 shadow-2xl"
                    >
                      <div :class="['w-3 h-3 rounded-full animate-pulse shadow-[0_0_15px_rgba(255,255,255,0.5)]', activeTag === '正常驾驶' ? 'bg-green-400' : 'bg-red-500']" />
                      <span class="text-base font-chinese font-semibold tracking-wide">{{ activeTag }}</span>
                    </Motion>
                    <div class="text-[10px] font-mono opacity-30 uppercase tracking-[0.3em] bg-black/40 px-3 py-1 rounded-full backdrop-blur-sm">Live Analysis v2.4</div>
                  </div>
                  
                  <div class="flex gap-6">
                    <div class="bg-black/60 backdrop-blur-xl p-6 rounded-2xl border border-white/10 shadow-2xl">
                      <p class="text-[10px] uppercase opacity-40 mb-3 tracking-widest font-medium">Eye Closure Index</p>
                      <div class="w-40 h-1.5 bg-white/5 rounded-full overflow-hidden">
                        <Motion 
                          :animate="{ width: activeTag === '疲劳预警' ? '85%' : '15%' }"
                          :transition="{ duration: 1, easing: 'ease-in-out' }"
                          class="h-full bg-gradient-to-r from-white/40 to-white/80" 
                        />
                      </div>
                    </div>
                    <div class="bg-black/60 backdrop-blur-xl p-6 rounded-2xl border border-white/10 shadow-2xl">
                      <p class="text-[10px] uppercase opacity-40 mb-3 tracking-widest font-medium">Head Pose Stability</p>
                      <div class="w-40 h-1.5 bg-white/5 rounded-full overflow-hidden">
                        <Motion 
                          :animate="{ width: activeTag === '分心提醒' ? '70%' : '20%' }"
                          :transition="{ duration: 1, easing: 'ease-in-out' }"
                          class="h-full bg-gradient-to-r from-white/40 to-white/80" 
                        />
                      </div>
                    </div>
                  </div>
                </div>
              </div>

              <Motion class="liquid-glass p-10 rounded-[2.5rem] border border-white/10 flex flex-col justify-between shadow-2xl bg-white/[0.02]">
                <div>
                  <h3 class="text-2xl font-chinese font-bold mb-12 flex items-center gap-3">
                    <Activity :size="24" class="text-white/40" /> 实时仪表盘
                  </h3>
                  
                  <div class="space-y-10">
                    <div class="flex justify-between items-end">
                      <div>
                        <p class="text-[10px] uppercase opacity-40 mb-2 tracking-widest font-medium">当前行为状态</p>
                        <p class="text-3xl font-chinese font-bold tracking-tight">{{ activeTag }}</p>
                      </div>
                      <div class="text-right">
                        <p class="text-[10px] uppercase opacity-40 mb-2 tracking-widest font-medium">算法置信度</p>
                        <p class="text-2xl font-display font-semibold">98.4%</p>
                      </div>
                    </div>
                    
                    <div class="space-y-6">
                      <div>
                        <div class="flex justify-between text-[11px] mb-3 opacity-50 uppercase tracking-widest font-medium">
                          <span>情绪感知 (EfficientFace)</span>
                          <span class="text-white/80">愉悦度 65%</span>
                        </div>
                        <div class="h-1.5 bg-white/5 rounded-full overflow-hidden">
                          <div class="h-full bg-white/30 w-[65%]"></div>
                        </div>
                      </div>
                      <div>
                        <div class="flex justify-between text-[11px] mb-3 opacity-50 uppercase tracking-widest font-medium">
                          <span>系统危险等级评估</span>
                          <span :class="activeTag === '正常驾驶' ? 'text-green-400' : 'text-red-400 font-bold'">
                            {{ activeTag === '正常驾驶' ? '极低风险' : '高危预警' }}
                          </span>
                        </div>
                        <div class="h-1.5 bg-white/5 rounded-full overflow-hidden">
                          <Motion 
                            :animate="{ 
                              width: activeTag === '正常驾驶' ? '10%' : '85%',
                              backgroundColor: activeTag === '正常驾驶' ? 'rgba(255,255,255,0.2)' : 'rgba(248,113,113,0.6)'
                            }"
                            :transition="{ duration: 0.8 }"
                            class="h-full" 
                          />
                        </div>
                      </div>
                    </div>
                  </div>
                </div>
                
                <div class="pt-10 border-t border-white/5">
                  <p class="text-[11px] text-muted-foreground leading-relaxed font-chinese italic opacity-40">
                    * 核心引擎基于 YOLOv8 与 MediaPipe 多模态融合算法，实现亚秒级端到端响应与精准干预。
                  </p>
                </div>
              </Motion>
            </Motion>
          </section>

          <!-- Services -->
          <section id="services" class="relative z-10 px-6 py-40 max-w-7xl mx-auto">
            <div class="text-center mb-24">
              <h2 class="text-4xl md:text-6xl font-chinese font-bold mb-6 tracking-tight">核心功能</h2>
              <p class="text-muted-foreground font-chinese opacity-60 text-lg max-w-2xl mx-auto leading-relaxed">
                全栈式驾驶安全技术架构，从底层视觉识别到云端实时干预
              </p>
              <div class="w-16 h-[1px] bg-gradient-to-r from-transparent via-white/30 to-transparent mx-auto mt-10"></div>
            </div>
            <div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4 gap-8">
              <Motion
                v-for="(feature, idx) in features"
                :key="feature.title"
                :initial="{ opacity: 0, y: 20 }"
                :animate="{ opacity: 1, y: 0 }"
                :transition="{ duration: 0.8, delay: idx * 0.1, easing: [0.16, 1, 0.3, 1] }"
              >
                <div class="liquid-glass p-8 rounded-3xl border border-white/5 flex flex-col gap-4 group h-full">
                  <div class="w-12 h-12 rounded-2xl bg-white/5 flex items-center justify-center group-hover:bg-white group-hover:text-black transition-colors">
                    <component :is="feature.icon" :size="24" />
                  </div>
                  <h3 class="text-xl font-chinese font-bold mt-2">{{ feature.title }}</h3>
                  <p class="text-sm text-muted-foreground leading-relaxed font-chinese opacity-70">{{ feature.desc }}</p>
                </div>
              </Motion>
            </div>
          </section>

          <!-- About -->
          <section id="about" class="relative z-10 px-6 py-40">
            <div class="max-w-7xl mx-auto grid grid-cols-1 lg:grid-cols-2 gap-24 items-center">
              <Motion 
                :initial="{ opacity: 0, x: -30 }"
                :animate="{ opacity: 1, x: 0 }"
                :transition="{ duration: 1, easing: [0.16, 1, 0.3, 1] }"
                class="order-2 lg:order-1"
              >
                <h2 class="text-4xl md:text-6xl font-chinese font-bold mb-10 leading-tight tracking-tight">
                  见微知著<br />
                  <span class="text-muted-foreground">而立于不败之地</span>
                </h2>
                <p class="text-xl text-muted-foreground leading-relaxed font-chinese opacity-70 mb-16 max-w-xl">
                  “见微”源于对极致的追求。我们相信，伟大的成就往往始于对细节的精准把握。在数字化转型的浪潮中，我们致力于成为您最敏锐的眼睛，助您在千里的征途中安然前行。
                </p>
                
                <div class="grid grid-cols-2 gap-x-12 gap-y-12 border-t border-white/5 pt-12">
                  <div v-for="stat in stats" :key="stat.label" class="group">
                    <div class="flex items-center gap-3 mb-2 opacity-30 group-hover:opacity-60 transition-opacity">
                      <component :is="stat.icon" :size="14" />
                      <span class="text-[10px] uppercase tracking-[0.2em] font-bold">{{ stat.label }}</span>
                    </div>
                    <p class="text-4xl md:text-5xl font-display font-bold tracking-tighter">{{ stat.value }}</p>
                  </div>
                </div>
              </Motion>
              
              <Motion 
                :initial="{ opacity: 0, scale: 0.9 }"
                :animate="{ opacity: 1, scale: 1 }"
                :transition="{ duration: 1.2, easing: [0.16, 1, 0.3, 1] }"
                class="order-1 lg:order-2 aspect-[4/5] rounded-[3rem] overflow-hidden border border-white/10 shadow-2xl relative group"
              >
                <img 
                  src="https://picsum.photos/seed/vision/1000/1250" 
                  alt="Vision" 
                  class="w-full h-full object-cover opacity-50 group-hover:opacity-80 group-hover:scale-105 transition-all duration-1000"
                />
                <div class="absolute inset-0 bg-gradient-to-t from-black/60 via-transparent to-transparent" />
              </Motion>
            </div>
          </section>

          <!-- Application -->
          <section id="apply" class="relative z-10 px-6 py-32 max-w-7xl mx-auto">
            <Motion
              :initial="{ opacity: 0, y: 20 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 0.8, easing: [0.16, 1, 0.3, 1] }"
              class="text-center mb-12"
            >
              <h2 class="text-4xl md:text-5xl font-chinese font-bold mb-4 tracking-tight">开启您的安全旅程</h2>
              <p class="text-muted-foreground font-chinese opacity-60 text-base max-w-xl mx-auto leading-relaxed">
                提交申请后，我们将在 24 小时内与您联系。
              </p>
            </Motion>

            <Motion
              :initial="{ opacity: 0, y: 30 }"
              :animate="{ opacity: 1, y: 0 }"
              :transition="{ duration: 1, easing: [0.16, 1, 0.3, 1] }"
              class="max-w-2xl mx-auto liquid-glass p-10 md:p-12 rounded-[2.5rem] border border-white/10 shadow-2xl relative overflow-hidden bg-white/[0.01]"
            >
              <div class="absolute top-0 right-0 w-64 h-64 bg-white/[0.02] rounded-full blur-3xl -mr-32 -mt-32"></div>

              <form class="space-y-8 relative z-10" @submit.prevent="handleApplySubmit">
                <div class="grid grid-cols-1 md:grid-cols-2 gap-8">
                  <div class="space-y-2">
                    <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">您的姓名</label>
                    <input
                      v-model="applyForm.contactName"
                      type="text"
                      placeholder="输入姓名"
                      class="w-full bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
                    />
                  </div>
                  <div class="space-y-2">
                    <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">企业名称</label>
                    <input
                      v-model="applyForm.companyName"
                      type="text"
                      placeholder="输入企业名称"
                      class="w-full bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
                    />
                  </div>
                </div>

                <div class="grid grid-cols-1 md:grid-cols-2 gap-8">
                  <div class="space-y-2">
                    <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">联系方式</label>
                    <div class="relative">
                      <input
                        v-model="applyForm.email"
                        type="email"
                        placeholder="邮箱"
                        class="w-full bg-white/[0.03] rounded-xl pl-5 pr-12 py-3.5 text-sm focus:outline-none transition-colors placeholder:opacity-20"
                        :class="emailHasFeedback() ? (isEmailValid() ? 'border border-emerald-400/40 focus:border-emerald-300/60' : 'border border-red-400/40 focus:border-red-300/60') : 'border border-white/10 focus:border-white/30'"
                        @blur="emailTouched = true"
                        @input="emailTouched = true"
                      />
                      <div class="absolute right-4 top-1/2 -translate-y-1/2">
                        <CircleCheckBig v-if="emailHasFeedback() && isEmailValid()" :size="18" class="text-emerald-400" />
                        <CircleX v-else-if="emailHasFeedback() && !isEmailValid()" :size="18" class="text-red-400" />
                      </div>
                    </div>
                    <p v-if="emailHasFeedback() && !isEmailValid()" class="text-[11px] text-red-300 ml-1">请输入正确的邮箱地址</p>
                    <p v-else-if="emailHasFeedback() && isEmailValid()" class="text-[11px] text-emerald-300 ml-1">邮箱格式正确</p>
                  </div>
                  <div class="space-y-2">
                    <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">自定义密码</label>
                    <input
                      v-model="applyForm.password"
                      type="password"
                      placeholder="可选，留空则自动生成"
                      class="w-full bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
                    />
                  </div>
                </div>

                <div class="space-y-2">
                  <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">邮箱验证码</label>
                  <div class="flex flex-col sm:flex-row gap-3">
                    <input
                      v-model="applyForm.verifyCode"
                      type="text"
                      placeholder="输入收到的验证码"
                      class="flex-1 bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20"
                    />
                    <button
                      type="button"
                      :disabled="sendingVerifyCode || verifyCodeCountdown > 0"
                      @click="handleSendVerifyCode"
                      class="sm:min-w-[132px] bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm font-semibold hover:border-white/30 hover:bg-white/[0.06] transition-all disabled:opacity-50 disabled:cursor-not-allowed"
                    >
                      {{ sendingVerifyCode ? '发送中...' : verifyCodeCountdown > 0 ? `${verifyCodeCountdown}s后重发` : '发送验证码' }}
                    </button>
                  </div>
                </div>

                <div class="space-y-2">
                  <label class="text-[10px] uppercase tracking-[0.3em] opacity-40 font-bold ml-1">需求简述</label>
                  <textarea
                    v-model="applyForm.purpose"
                    rows="3"
                    placeholder="请简要描述您的安全管理需求..."
                    class="w-full bg-white/[0.03] border border-white/10 rounded-xl px-5 py-3.5 text-sm focus:outline-none focus:border-white/30 transition-colors placeholder:opacity-20 resize-none"
                  />
                </div>

                <div v-if="applyError" class="rounded-2xl border border-red-400/20 bg-red-400/10 px-4 py-3 text-sm text-red-300">
                  {{ applyError }}
                </div>
                <div v-if="applySuccess" class="rounded-2xl border border-emerald-400/20 bg-emerald-400/10 px-4 py-3 text-sm text-emerald-200">
                  <div>{{ applySuccess }}</div>
                  <div v-if="suggestedUsername" class="mt-1 opacity-80">建议登录账号：{{ suggestedUsername }}</div>
                </div>

                <div class="pt-2">
                  <button :disabled="applySubmitting" class="w-full liquid-glass cta-button-glow animate-pulse-glow rounded-full py-5 text-sm font-bold text-foreground hover:scale-[1.02] transition-all interactive font-chinese flex items-center justify-center gap-3 group disabled:opacity-60 disabled:cursor-not-allowed">
                    {{ applySubmitting ? '提交中...' : '提交申请' }} <ArrowRight :size="18" class="group-hover:translate-x-1 transition-transform" />
                  </button>
                </div>
              </form>
            </Motion>
          </section>
        </main>

        <!-- Footer -->
        <footer id="contact" class="relative z-10 px-12 py-16 border-t border-white/5 w-full">
          <div class="flex flex-col md:flex-row justify-between items-center gap-8 text-center md:text-left">
            <div class="flex flex-col items-center md:items-start gap-2">
              <h2 class="text-3xl font-kaiti">见微</h2>
              <p class="text-[10px] uppercase tracking-[0.4em] opacity-30 font-chinese">洞察秋毫 · 安行千里</p>
            </div>
            
            <div class="flex flex-col md:flex-row gap-8 md:gap-16 items-center">
              <div class="flex flex-col items-center md:items-start gap-1">
                <p class="text-[9px] uppercase tracking-widest opacity-20 font-bold">EMAIL</p>
                <p class="text-sm text-muted-foreground hover:text-white transition-colors">contact@example.invalid</p>
              </div>
              <div class="flex flex-col items-center md:items-start gap-1">
                <p class="text-[9px] uppercase tracking-widest opacity-20 font-bold">PHONE</p>
                <p class="text-sm text-muted-foreground hover:text-white transition-colors">演示环境</p>
              </div>
            </div>
          </div>
          
          <div class="mt-12 pt-8 border-t border-white/5 flex justify-center items-center text-[9px] uppercase tracking-[0.3em] opacity-20">
            <p>© 2026 JIANWEI. ALL RIGHTS RESERVED.</p>
          </div>
        </footer>

      <div class="fixed bottom-12 left-1/2 -translate-x-1/2 text-white/40 text-[10px] tracking-[0.6em] font-chinese pointer-events-none uppercase font-bold z-20">
        探索见微 · JIANWEI
      </div>
    </div>
  </div>
</template>
