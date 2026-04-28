<script setup lang="ts">
import { ref, computed, onMounted, nextTick } from 'vue';
import { 
  Search, Sparkles, Newspaper, MessageSquare, 
  ArrowRight, Calendar, Globe, Zap, 
  CheckCircle2, Info, Share2, Bookmark,
  RotateCcw, Send, Bot, User, Filter,
  TrendingUp, Clock, ExternalLink, Loader2, ShieldAlert,
  ChevronRight, BookmarkPlus, ThumbsUp, MoreHorizontal,
  ChevronLeft, Command, Heart, LayoutGrid, Plus
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import VueMarkdown from 'vue-markdown-render';

const props = defineProps<{
  activeSubTab: string;
}>();

const emit = defineEmits(['update:activeSubTab']);

const { themeClasses, currentTheme } = useTheme();

// --- LOGIC STATE ---
const query = ref('');
const isProcessing = ref(false);
const activeBranch = ref<'A' | 'B' | null>(null);

// --- BRANCH A DATA (NEWS) ---
const newsDetail = ref('');
const newsSummary = ref('');
const newsLinks = ref<any[]>([]);

// --- BRANCH B DATA (CHAT) ---
const chatHistory = ref<{ role: 'ai' | 'user'; content: string }[]>([]);
const chatSessions = ref<{ id: string; title: string; messages: { role: 'ai' | 'user'; content: string }[] }[]>([]);
const activeSessionId = ref<string | null>(null);
const isHistorySidebarOpen = ref(true);
const chatScrollRef = ref<HTMLElement | null>(null);

const newsKeywords = ["新闻", "推送", "定时", "今日", "动态", "资讯", "行业", "新规", "整治"];

const processRequest = async (overrideQuery?: string) => {
  if (isProcessing.value) return;
  
  const input = overrideQuery || query.value.trim();
  if (!input && !overrideQuery && !activeBranch.value) return;
  
  isProcessing.value = true;
  
  // Logic: Branch A if contains keywords or specific news query or empty at start
  const isNews = newsKeywords.some(k => input.includes(k)) || (input.length === 0 && !activeBranch.value) || props.activeSubTab === 'smart-feed';
  
  if (isNews && props.activeSubTab === 'smart-feed') {
    activeBranch.value = 'A';
    
    // Simulate API Response
    setTimeout(() => {
      newsSummary.value = "2026年4月起，全国交通执法进入AI全域智能监管阶段，重点整治分心驾驶。分心驾驶行为全国统一处罚标准，普通道路记 3分，高速公路/城市快速路记 9分，罚款 20-200元。AI智能抓拍设备全国联网约 320万套，实现 24小时自动识别分心驾驶等行为。";
      
      newsDetail.value = `### 📜 分心驾驶：全国统一处罚标准

根据现行法规，分心驾驶的处罚标准全国统一，不存在地区差异。

**1. 违法行为认定**
- **法律定义**：驾驶时不得有拨打接听手持电话、观看电视等妨碍安全驾驶的行为。
- **常见情形**：
  - 手持手机接打电话、发微信、刷视频、玩游戏。
  - 低头操作导航、点外卖、扫码支付。
  - 弯腰捡拾物品、与乘客激烈交谈等导致注意力明显转移的行为。

**2. 处罚标准**
- **罚款**：20-200元。
- **记分**：
  - **普通道路**：记 **3分**。
  - **高速公路/城市快速路**：记 **9分**。

---

### 📈 2026年4月整治重点：AI智能抓拍

自2026年4月1日起，全国交通执法进入“AI全域智能监管、全年常态化严管”阶段，分心驾驶是重点整治对象。

- **AI抓拍设备**：全国已联网约320万套4K高清+AI智能抓拍设备，覆盖高速、城市道路、乡村公路等。
- **执法特点**：通过4K超高清、红外夜视等技术，AI能清晰识别车内驾驶员是否手持手机，并自动生成证据链。

---

### 💡 安全驾驶实用建议

为避免被罚并保障安全，建议养成以下习惯：

- **提前准备**：上车前将手机固定在支架上，并提前设置好导航。
- **使用免提**：如需通话，尽量使用车载蓝牙、耳机或免提功能。
- **安全停车**：若需长时间操作手机，务必将车辆停放在安全区域后再进行。`;

      newsLinks.value = [
        { title: "2026 交通新规全面落地：深度解读 AI 执法细则", url: "#", source: "搜索引擎", date: "2026.04.22" },
        { title: "4月1日起出行新规落地！开车坐车必看这些变化", url: "#", source: "懂车帝", date: "2026.04.18" },
        { title: "AI智能抓拍系统全国联网，分心驾驶无所遁形", url: "#", source: "行业观察", date: "2026.04.16" },
        { title: "4月1日起交通新规来了！车主骑手速查，别再被罚", url: "#", source: "懂车帝", date: "2026.04.15" },
        { title: "交通管理部：二季度将重点整治货运车辆违规行为", url: "#", source: "新华网", date: "2026.04.14" },
        { title: "2026年4月1日起，出行全品类新规落地汇总", url: "#", source: "懂车帝", date: "2026.04.12" },
        { title: "自动驾驶车辆事故责任认定指南（2026试行版）", url: "#", source: "法律中枢", date: "2026.04.10" },
        { title: "未来出行报：低空飞行交通管控系统开启测试", url: "#", source: "科技资讯", date: "2026.04.08" }
      ];
      isProcessing.value = false;
    }, 1200);
  } else {
    activeBranch.value = 'B';
    emit('update:activeSubTab', 'ai-consultant');
    
    // Start session if history is empty
    if (chatHistory.value.length === 0) {
      const newId = Date.now().toString();
      chatSessions.value.unshift({
        id: newId,
        title: input,
        messages: []
      });
      activeSessionId.value = newId;
    }

    chatHistory.value.push({ role: 'user', content: input });
    query.value = '';
    
    setTimeout(() => {
      const response = `针对您提出的 **“${input}”**，作为您的 AI 驾驶顾问，我建议：\n\n1. **风险识别**：识别潜在分心因子，如电子设备、车内饰品或乘客干扰。\n2. **合规审查**：检查现有载具配置是否符合 2026 年最新分心驾驶监管标准。\n3. **实时修正**：建议调整座舱内的预警阀值，确保护系统在复杂路况下的灵敏度，并在必要时启用驾驶专注辅助模式。\n\n您需要我为您生成一份更详细的专项安全风险分析报告吗？`;
      
      chatHistory.value.push({ role: 'ai', content: response });
      
      // Update session backup
      if (chatSessions.value.length > 0) {
        chatSessions.value[0].messages = [...chatHistory.value];
      }
      
      scrollToBottom();
      isProcessing.value = false;
    }, 1500);
  }
};

const selectSession = (session: any) => {
  activeSessionId.value = session.id;
  chatHistory.value = [...session.messages];
  scrollToBottom();
};

const startNewChat = () => {
  chatHistory.value = [];
  activeSessionId.value = null;
};

const scrollToBottom = async () => {
  await nextTick();
  if (chatScrollRef.value) {
    chatScrollRef.value.scrollTo({
      top: chatScrollRef.value.scrollHeight,
      behavior: 'smooth'
    });
  }
};

onMounted(() => {
  if (props.activeSubTab === 'smart-feed' && !newsDetail.value) {
    processRequest("今日交通资讯推送");
  }
});
</script>

<template>
  <div class="h-full flex flex-col no-scrollbar relative animate-fade-rise overflow-hidden max-h-screen">
    
    <!-- MAIN VIEWPORT -->
    <div class="flex-1 overflow-hidden flex flex-col">
       <transition name="fade" mode="out-in">
          
          <!-- BRANCH A: NEWS FEED (Top Summary, Split Bottom) -->
          <div v-if="activeSubTab === 'smart-feed'" key="news" class="flex-1 flex flex-col pt-4 space-y-6 overflow-hidden">
             
             <!-- Search Bar (Unified) -->
             <div class="max-w-4xl mx-auto w-full px-4 shrink-0">
                <div :class="['p-1 rounded-[2rem] border transition-all duration-500 shadow-xl relative z-50', themeClasses.surface, themeClasses.border, isProcessing ? 'ring-2 ring-blue-500/20' : '']">
                   <div class="flex items-center gap-2 p-1">
                      <div class="flex-1 relative flex items-center">
                         <div class="absolute left-5 text-blue-500 opacity-40">
                            <Newspaper v-if="!isProcessing" :size="18" />
                            <Loader2 v-else :size="18" class="animate-spin" />
                         </div>
                         <input v-model="query" @keyup.enter="processRequest()" type="text" placeholder="检索行业动态、交通政策..." :class="['w-full pl-14 pr-16 py-4 rounded-[1.5rem] border-none text-[14px] font-bold bg-transparent outline-none placeholder:opacity-20', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']" />
                         <button @click="processRequest()" class="absolute right-2 p-3 bg-blue-600 text-white rounded-[1.2rem] hover:scale-105 active:scale-95 transition-all shadow-lg shadow-blue-600/30">
                            <ArrowRight :size="16" />
                         </button>
                      </div>
                   </div>
                </div>
             </div>

             <!-- Scrollable Wrapper for Content -->
             <div class="flex-1 overflow-y-auto no-scrollbar space-y-6 px-4">
                <!-- Summary Card at Top -->
                <div v-if="newsSummary" :class="['max-w-6xl mx-auto rounded-[2.5rem] border overflow-hidden p-8 relative shadow-lg', themeClasses.surface, themeClasses.border]">
                   <div class="absolute right-8 top-[-20px] opacity-10 rotate-12">
                      <TrendingUp :size="80" />
                   </div>
                   <div class="flex items-center gap-3 text-blue-500 mb-4">
                      <span class="text-[10px] font-black uppercase tracking-[0.4em]">今日概览 / Summary Brief</span>
                   </div>
                   <p class="text-[17px] font-bold leading-relaxed tracking-tight" :class="currentTheme === 'snow' ? 'text-slate-800' : 'text-white/90'">
                      {{ newsSummary }}
                   </p>
                </div>

                <!-- Split Content: Left Report Area, Right Sidebar -->
                <div class="max-w-6xl mx-auto grid grid-cols-12 gap-8 pb-12 items-start h-[700px]">
                   <!-- Left: Report Card with Fixed Scroll Area -->
                   <div class="col-span-12 lg:col-span-8 flex flex-col h-full overflow-hidden">
                      <div v-if="newsDetail" :class="['rounded-[2.5rem] border shadow-md flex flex-col h-full overflow-hidden', themeClasses.surface, themeClasses.border]">
                         <div class="px-10 py-6 border-b border-white/5 flex items-center justify-between shrink-0">
                            <div class="flex items-center gap-3">
                               <span :class="['text-[11px] font-black uppercase tracking-widest', currentTheme === 'snow' ? 'text-black' : 'text-white/60']">AI 深度研报</span>
                            </div>
                            <div class="flex items-center gap-3 text-[10px] font-bold opacity-30">
                               约 3 分钟阅读
                            </div>
                         </div>
                         <!-- Fixed Height Scrollable Content -->
                         <div class="flex-1 overflow-y-auto p-10 custom-scrollbar">
                            <div :class="['markdown-body', currentTheme === 'snow' ? 'text-slate-800' : 'text-slate-200']">
                               <VueMarkdown :source="newsDetail" />
                            </div>
                         </div>
                         <div class="px-10 py-4 bg-black/5 flex justify-between items-center text-[9px] font-bold opacity-30 uppercase tracking-[0.2em] shrink-0 border-t border-white/5">
                            <span>NEURAL CORE · VERIFIED</span>
                            <span>2026.04.22</span>
                         </div>
                      </div>

                      <div v-if="!isProcessing && !newsDetail" class="h-full flex flex-col items-center justify-center border-2 border-dashed border-white/5 rounded-[2.5rem] opacity-20">
                         <Newspaper :size="48" class="mb-4" />
                         <p class="text-xs font-black uppercase tracking-widest">等待报告解析...</p>
                      </div>
                   </div>

                   <!-- Right: Sidebar News -->
                   <div class="col-span-12 lg:col-span-4 flex flex-col h-full overflow-hidden">
                      <div :class="['rounded-[2.5rem] border shadow-md flex flex-col h-full overflow-hidden', themeClasses.surface, themeClasses.border]">
                         <h3 class="px-8 py-6 text-[10px] font-black uppercase tracking-[0.4em] opacity-30 flex items-center gap-2 border-b border-white/5 shrink-0">
                            相关讯息推荐
                         </h3>
                         <div class="flex-1 overflow-y-auto p-8 custom-scrollbar space-y-4">
                            <a v-for="(link, idx) in newsLinks" :key="idx" href="#" 
                               class="group p-5 rounded-2xl border border-white/5 hover:border-blue-500/20 hover:bg-blue-500/5 transition-all flex flex-col gap-3 bg-black/[0.02]">
                               <div class="flex items-center justify-between">
                                  <span class="text-[8px] font-black uppercase tracking-widest text-blue-500/60">{{ link.source }}</span>
                                  <span class="text-[8px] font-mono opacity-20">{{ link.date }}</span>
                               </div>
                               <h4 :class="['text-[15px] font-bold leading-tight group-hover:text-blue-500 transition-colors', currentTheme === 'snow' ? 'text-slate-900' : 'text-white/90']">
                                  {{ link.title }}
                               </h4>
                            </a>
                            <div v-if="!newsLinks.length" class="py-12 text-center opacity-10 h-full flex flex-col justify-center">
                               <Globe :size="32" class="mx-auto mb-2" />
                            </div>
                         </div>
                      </div>
                   </div>
                </div>
             </div>
          </div>

          <!-- BRANCH B: AI Q/A (GEMINI STYLE REFINED) -->
          <div v-else-if="activeSubTab === 'ai-consultant'" key="chat" class="flex-1 flex relative overflow-hidden">
             
             <!-- Sidebar for History (New) -->
             <transition name="slide">
               <div v-if="isHistorySidebarOpen" :class="['w-80 border-r flex flex-col shrink-0 overflow-hidden transition-all', themeClasses.surface, themeClasses.border]">
                  <div class="p-6 border-b border-white/5 flex items-center justify-between">
                     <h3 class="text-[10px] font-black uppercase tracking-[0.4em] opacity-30">会话档案 / History</h3>
                     <button @click="startNewChat" class="p-2 rounded-lg hover:bg-blue-500/10 text-blue-500 transition-all">
                        <Plus :size="16" />
                     </button>
                  </div>
                  <div class="flex-1 overflow-y-auto p-4 space-y-2 custom-scrollbar">
                     <button 
                        v-for="session in chatSessions" 
                        :key="session.id"
                        @click="selectSession(session)"
                        :class="['w-full text-left p-4 rounded-2xl text-xs font-bold truncate transition-all', 
                                activeSessionId === session.id 
                                  ? (currentTheme === 'snow' ? 'bg-blue-50 text-blue-600 border border-blue-100 shadow-sm' : 'bg-blue-500/20 text-blue-400 border border-blue-500/30 shadow-lg shadow-blue-500/5') 
                                  : 'hover:bg-white/5 opacity-40 hover:opacity-100']">
                        {{ session.title }}
                     </button>
                     <div v-if="chatSessions.length === 0" class="py-20 text-center opacity-10 flex flex-col items-center gap-2">
                        <MessageSquare :size="24" />
                        <span class="text-[9px] font-black uppercase tracking-widest">暂无记录</span>
                     </div>
                  </div>
               </div>
             </transition>

             <!-- Chat Container -->
             <div class="flex-1 flex flex-col relative overflow-hidden">
                <!-- Sidebar Toggle Button -->
                <button @click="isHistorySidebarOpen = !isHistorySidebarOpen" 
                        :class="['absolute left-6 top-6 z-50 p-2 rounded-xl border opacity-40 hover:opacity-100 transition-all shadow-sm', 
                                 currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-600' : 'bg-black/10 hover:bg-white/5 border-white/5']">
                   <ChevronLeft :size="18" :class="['transition-transform', !isHistorySidebarOpen ? 'rotate-180' : '']" />
                </button>

                <!-- Scroll Area -->
                <div ref="chatScrollRef" class="flex-1 overflow-y-auto px-6 md:px-20 lg:px-32 pt-20 pb-48 custom-scrollbar">
                
                <!-- Initial State -->
                <div v-if="chatHistory.length === 0" class="h-full flex flex-col items-center justify-center space-y-12 max-w-4xl mx-auto py-20">
                   <div class="text-center space-y-6">
                      <h2 :class="['text-5xl md:text-6xl font-black tracking-tighter pb-2', 
                                   currentTheme === 'snow' ? 'text-black' : 
                                   currentTheme === 'obsidian' ? 'text-white' :
                                   'bg-gradient-to-r from-blue-400 via-indigo-500 to-amber-400 bg-clip-text text-transparent uppercase']">
                         您好，
                      </h2>
                      <p class="text-base md:text-xl font-bold opacity-30 uppercase tracking-[0.3em]" :class="currentTheme === 'snow' ? 'text-slate-900' : 'text-white'">
                         我是您的 AI 驾驶安全顾问
                      </p>
                   </div>
                   
                   <!-- Center Input -->
                   <div class="w-full max-w-2xl relative group">
                      <div class="absolute -inset-2 bg-blue-500/10 blur-3xl opacity-0 group-hover:opacity-100 transition-opacity rounded-full"></div>
                      <div :class="['relative p-1.5 rounded-[2.5rem] border transition-all duration-700 shadow-xl', 
                                    themeClasses.surface, themeClasses.border, isProcessing ? 'ring-4 ring-blue-500/10' : 'hover:border-blue-500/30']">
                         <div class="flex items-center gap-4 px-4">
                            <div class="text-blue-500">
                               <Sparkles v-if="!isProcessing" :size="20" />
                               <Loader2 v-else :size="20" class="animate-spin" />
                            </div>
                            <input v-model="query" @keyup.enter="processRequest()" type="text" placeholder="输入问题或点击下方建议..." :class="['w-full py-5 bg-transparent border-none text-[17px] font-bold outline-none placeholder:opacity-20 transition-all', currentTheme === 'snow' ? 'text-slate-900' : 'text-white']" />
                            <button @click="processRequest()" class="p-4 bg-blue-600 text-white rounded-[1.5rem] hover:scale-105 active:scale-95 transition-all shadow-xl shadow-blue-600/40">
                               <Send :size="18" />
                            </button>
                         </div>
                      </div>
                   </div>

                   <!-- Quick Suggestions -->
                   <div class="flex flex-wrap justify-center gap-3">
                      <button v-for="q in ['分心驾驶记分标准', '2026出行新动态', 'AI系统预警调优']" :key="q" @click="processRequest(q)"
                              :class="['px-5 py-3 rounded-2xl border text-[10px] font-black uppercase tracking-widest transition-all opacity-40 hover:opacity-100 hover:border-blue-500/30',
                                       currentTheme === 'snow' ? 'bg-white border-slate-200 text-slate-600' : 'bg-white/5 border-white/5']">
                         {{ q }}
                      </button>
                   </div>
                </div>

                <!-- Chat History -->
                <div v-else class="max-w-3xl mx-auto space-y-20 py-10">
                   <div v-for="(msg, idx) in chatHistory" :key="idx" :class="['flex gap-8 group', msg.role === 'user' ? 'justify-end' : '']">
                      <!-- AI Icon -->
                      <div v-if="msg.role === 'ai'" class="w-10 h-10 rounded-full bg-blue-600 text-white flex items-center justify-center shrink-0 shadow-lg shadow-blue-600/20 mt-1">
                         <Bot :size="18" />
                      </div>

                      <!-- Content Flow (Smaller text, polished) -->
                      <div class="flex-1 space-y-4 max-w-2xl">
                         <div :class="[
                            'text-[15px] md:text-[16px] leading-[1.8] font-medium tracking-wide',
                            msg.role === 'user' 
                              ? (currentTheme === 'snow' ? 'p-6 rounded-[2rem] bg-slate-100 text-slate-800' : 'p-6 rounded-[2rem] bg-white/5 border border-white/10 text-white') 
                              : (currentTheme === 'snow' ? 'text-slate-700' : 'text-slate-200')
                         ]">
                            <div v-if="msg.role === 'user'" class="flex items-center gap-2 mb-2 opacity-20 text-[9px] font-black uppercase tracking-widest">
                               <User :size="10" /> Driver Input
                            </div>
                            <VueMarkdown v-if="msg.role === 'ai'" :source="msg.content" />
                            <span v-else>{{ msg.content }}</span>

                            <!-- Gemini Style Sub-Actions -->
                            <div v-if="msg.role === 'ai'" class="mt-8 flex items-center gap-8 opacity-0 group-hover:opacity-40 transition-all">
                               <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500"><ThumbsUp :size="12" /> Helpful</button>
                               <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500 group/retry"><RotateCcw :size="12" class="group-hover/retry:rotate-180 transition-transform duration-500" /> Retry</button>
                               <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500"><Share2 :size="12" /> Export</button>
                            </div>
                         </div>
                      </div>
                   </div>

                   <!-- Generation Pulse -->
                   <div v-if="isProcessing" class="flex gap-8 opacity-40">
                      <div class="w-10 h-10 rounded-full bg-blue-500/10 flex items-center justify-center animate-pulse">
                         <Sparkles :size="18" class="text-blue-400" />
                      </div>
                      <div class="space-y-3 py-3 flex-1 max-w-sm">
                         <div class="h-1.5 w-full bg-blue-500/10 rounded animate-pulse"></div>
                         <div class="h-1.5 w-4/6 bg-blue-500/10 rounded animate-pulse delay-100"></div>
                      </div>
                   </div>
                </div>
             </div>

             <!-- Bottom Input Rail -->
             <div v-if="chatHistory.length > 0" :class="['absolute bottom-0 left-0 right-0 p-8 pt-20 z-50 pointer-events-none bg-gradient-to-t via-transparent to-transparent', currentTheme === 'snow' ? 'from-white' : 'from-[#0f1115]']">
                <div class="max-w-2xl mx-auto w-full pointer-events-auto">
                   <div :class="['p-1.5 rounded-[2.5rem] border shadow-2xl group transition-all', 
                                currentTheme === 'snow' ? 'bg-white' : 
                                currentTheme === 'sky' ? themeClasses.surface : 'bg-black/40 backdrop-blur-3xl',
                                themeClasses.border, isProcessing ? 'ring-2 ring-blue-500/20' : 'hover:border-blue-500/30']">
                      <div class="relative flex items-center px-4">
                         <div class="absolute left-4 text-blue-500/20 group-focus-within:text-blue-500 transition-colors">
                            <Command :size="16" />
                         </div>
                         <input v-model="query" @keyup.enter="processRequest()" type="text" placeholder="继续补充问题..." 
                                :class="['w-full pl-10 pr-16 py-4 bg-transparent border-none text-[15px] font-bold outline-none focus:ring-0 transition-all opacity-100 placeholder:opacity-20', 
                                         currentTheme === 'snow' ? 'text-slate-900' : 'text-white']" />
                         <button @click="processRequest()" class="absolute right-2 p-3 bg-blue-600 text-white rounded-2xl transition-all shadow-xl shadow-blue-600/30">
                            <Send :size="16" />
                         </button>
                      </div>
                   </div>
                </div>
             </div>
          </div>
       </div>
    </transition>
    </div>
  </div>
</template>

<style>
/* Markdown Content: News & Chat Specific Enhancements */
.markdown-body {
  font-family: inherit;
  color: inherit;
}
.markdown-body h1, .markdown-body h2, .markdown-body h3 {
  font-weight: 900;
  letter-spacing: -0.02em;
  margin-top: 1.5rem;
  margin-bottom: 1rem;
  color: inherit;
  line-height: 1.25;
}
.markdown-body h3 { font-size: 1.3rem; }
.markdown-body p { margin-bottom: 1.25rem; line-height: 1.8; font-size: inherit; }
.markdown-body ul, .markdown-body ol { margin-left: 1.5rem; margin-bottom: 1.25rem; }
.markdown-body ul { list-style-type: disc; }
.markdown-body li { margin-bottom: 0.5rem; }
.markdown-body blockquote {
  border-left: 4px solid #3b82f6;
  padding: 1rem 1.5rem;
  background: rgba(59, 130, 246, 0.05);
  border-radius: 0 1.5rem 1.5rem 0;
  font-style: italic;
  margin: 1.5rem 0;
  opacity: 0.8;
}
.markdown-body hr { border: 0; border-top: 1px solid rgba(59, 130, 246, 0.1); margin: 2rem 0; }
.markdown-body strong { font-weight: 800; }
[data-theme='snow'] .markdown-body strong { color: black; }
[data-theme='dark'] .markdown-body strong { color: #3b82f6; }

.animate-fade-rise { animation: fadeRise 0.8s cubic-bezier(0.16, 1, 0.3, 1); }
@keyframes fadeRise { from { opacity: 0; transform: translateY(20px); } to { opacity: 1; transform: translateY(0); } }

.fade-enter-active, .fade-leave-active { transition: all 0.4s ease; }
.fade-enter-from { opacity: 0; transform: scale(0.99); }
.fade-leave-to { opacity: 0; transform: scale(1.01); }

.slide-enter-active, .slide-leave-active { transition: all 0.5s cubic-bezier(0.16, 1, 0.3, 1); }
.slide-enter-from, .slide-leave-to { width: 0; opacity: 0; transform: translateX(-20px); }

.animate-fade-in { animation: fadeIn 0.6s cubic-bezier(0.23, 1, 0.32, 1) forwards; }
@keyframes fadeIn { from { opacity: 0; transform: translateY(15px); } to { opacity: 1; transform: translateY(0); } }

.custom-scrollbar::-webkit-scrollbar { width: 4px; }
.custom-scrollbar::-webkit-scrollbar-thumb { background: rgba(59, 130, 246, 0.1); border-radius: 10px; }
</style>
