<script setup lang="ts">
import { ChevronRight } from 'lucide-vue-next';
import { useRouter } from 'vue-router';
import { useTheme } from '../../composables/useTheme';

const props = defineProps<{
  moduleName: string;
  icon: any;
}>();

const { themeClasses } = useTheme();
const router = useRouter();

const goHome = () => {
  router.push('/admin/monitor');
};
</script>

<template>
  <div :class="['h-[700px] flex flex-col items-center justify-center border relative overflow-hidden group', themeClasses.surface, themeClasses.border]">
     <div class="absolute inset-0 pointer-events-none opacity-[0.04] grid-pattern group-hover:opacity-[0.08] transition-opacity"></div>
     
     <div class="relative mb-20">
        <div :class="['w-32 h-32 border-2 flex items-center justify-center rounded-[3rem] transition-all group-hover:rotate-90 duration-1000 group-hover:scale-125', themeClasses.border, themeClasses.item]">
           <component :is="icon" :size="48" stroke-width="1" class="opacity-40" />
        </div>
        <div class="absolute -inset-8 border border-current opacity-5 rounded-full animate-ping pointer-events-none"></div>
     </div>

     <h2 class="text-4xl font-display italic mb-8 tracking-widest opacity-80">模块同步中 / {{ moduleName }}</h2>
     <p :class="['text-xs font-mono opacity-30 uppercase tracking-[0.5em] max-w-lg text-center leading-[2.5] italic px-12', themeClasses.text]">
        神经网络引擎正在同步历史数据流与加密数据集。请稍候...
     </p>
     
     <div class="mt-20 group-hover:translate-y-[-5px] transition-transform" @click="goHome">
        <button :class="['px-12 py-5 border text-[13px] font-bold uppercase tracking-[0.5em] flex items-center gap-6 transition-all relative overflow-hidden', themeClasses.border, 'hover:px-16']">
           <div class="absolute inset-x-0 bottom-0 h-0 transition-all group-hover:h-full bg-current opacity-5 pointer-events-none"></div>
           <ChevronRight :size="20" class="group-hover:translate-x-2 transition-transform" /> 返回控制中枢
        </button>
     </div>
  </div>
</template>

<style scoped>
.font-display { font-family: 'Instrument Serif', serif; }
.grid-pattern {
  background-image: radial-gradient(rgba(255, 255, 255, 0.05) 1px, transparent 1px);
  background-size: 40px 40px;
}
</style>
