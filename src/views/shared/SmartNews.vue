<script setup lang="ts">
import { ref, onMounted, nextTick, watch } from 'vue';
import {
  Sparkles,
  Newspaper,
  MessageSquare,
  ArrowRight,
  Globe,
  Share2,
  RotateCcw,
  Send,
  Bot,
  User,
  TrendingUp,
  Loader2,
  ChevronLeft,
  ThumbsUp,
  Command,
  Plus,
} from 'lucide-vue-next';
import { useTheme } from '../../composables/useTheme';
import VueMarkdown from 'vue-markdown-render';
import { fetchSmartNews, streamSmartNews } from '../../api/news';
import { listChatSessions, askAiChat, type AiChatSessionVO, type AiChatMessageVO } from '../../api/aiChat';
import type { SmartNewsData, SmartNewsLink } from '../../api/types';

const props = defineProps<{
  activeSubTab: string;
}>();

const emit = defineEmits(['update:activeSubTab']);

const { themeClasses, currentTheme } = useTheme();

const DEFAULT_NEWS_QUERY = ' ';
const NEWS_KEYWORDS = ['新闻', '推送', '定时', '今日', '动态', '资讯', '行业'];

const query = ref('');
const isProcessing = ref(false);
const activeBranch = ref<'A' | 'B' | null>(null);

const newsDetail = ref('');
const newsSummary = ref('');
const newsLinks = ref<SmartNewsLink[]>([]);
const latestNewsPayload = ref<SmartNewsData | null>(null);

const chatSessions = ref<AiChatSessionVO[]>([]);
const currentSessionId = ref<number | null>(null);
const chatHistory = ref<AiChatMessageVO[]>([]);
const isHistorySidebarOpen = ref(true);
const chatScrollRef = ref<HTMLElement | null>(null);

const normalizeInput = (value?: string) => value?.trim() ?? '';
const isNewsIntent = (input: string) => !input || NEWS_KEYWORDS.some((keyword) => input.includes(keyword));
const buildRequestQuery = (input: string, preferNews: boolean) => (!input && preferNews ? DEFAULT_NEWS_QUERY : input);
const buildDisplayQuery = (input: string, preferNews: boolean) => (!input && preferNews ? ' ' : input);

const applyNewsPayload = (payload?: SmartNewsData | null, fallbackContent = '') => {
  if (!payload) {
    newsDetail.value = fallbackContent;
    newsSummary.value = fallbackContent.length > 120 ? `${fallbackContent.slice(0, 120)}...` : fallbackContent;
    newsLinks.value = [];
    return;
  }
  latestNewsPayload.value = payload;
  newsSummary.value = payload.summary || newsSummary.value || fallbackContent;
  newsDetail.value = payload.detail || fallbackContent || newsDetail.value;
  newsLinks.value = payload.links || [];
};

const loadChatSessions = async () => {
  try {
    chatSessions.value = await listChatSessions();
  } catch (error) {
    console.error('Failed to load chat sessions:', error);
  }
};

const loadSessionMessages = (session: AiChatSessionVO) => {
  currentSessionId.value = session.id;
  chatHistory.value = session.messages || [];
  scrollToBottom();
};

const processRequest = async (overrideQuery?: string) => {
  if (isProcessing.value) return;

  const input = normalizeInput(overrideQuery ?? query.value);
  const preferNews = props.activeSubTab === 'smart-feed' || isNewsIntent(input);
  const requestQuery = buildRequestQuery(input, preferNews);
  const displayQuery = buildDisplayQuery(input, preferNews);

  isProcessing.value = true;

  if (preferNews && props.activeSubTab === 'smart-feed') {
    activeBranch.value = 'A';
    latestNewsPayload.value = null;
    newsSummary.value = '';
    newsDetail.value = '';
    newsLinks.value = [];

    try {
      let streamed = '';
      let streamedPayload: SmartNewsData | null = null;

      await streamSmartNews(requestQuery, (payload) => {
        if (payload.type !== 'reply') {
          return;
        }

        if (payload.data) {
          streamedPayload = payload.data as SmartNewsData;
          applyNewsPayload(streamedPayload, streamedPayload.detail || streamed);
        }

        streamed += payload.content || '';
        if (!streamedPayload) {
          newsDetail.value = streamed;
          newsSummary.value = streamed.length > 120 ? `${streamed.slice(0, 120)}...` : streamed;
        }
      });

      const response = await fetchSmartNews(requestQuery);
      applyNewsPayload(response, streamed);
      query.value = '';
    } finally {
      isProcessing.value = false;
    }
    return;
  }

  activeBranch.value = 'B';
  try {
    const response = await askAiChat({
      sessionId: currentSessionId.value || undefined,
      content: displayQuery,
    });
    
    currentSessionId.value = response.sessionId;
    chatHistory.value = [...chatHistory.value, response.userMessage, response.aiMessage];
    
    emit('update:activeSubTab', 'ai-consultant');
    query.value = '';
    
    await loadChatSessions();
    scrollToBottom();
  } finally {
    isProcessing.value = false;
  }
};

const startNewChat = () => {
  currentSessionId.value = null;
  chatHistory.value = [];
};

const scrollToBottom = async () => {
  await nextTick();
  if (chatScrollRef.value) {
    chatScrollRef.value.scrollTo({
      top: chatScrollRef.value.scrollHeight,
      behavior: 'smooth',
    });
  }
};

watch(() => props.activeSubTab, async (newTab) => {
  if (newTab === 'ai-consultant') {
    await loadChatSessions();
  }
});

onMounted(async () => {
  if (props.activeSubTab === 'smart-feed' && !newsDetail.value) {
    processRequest(DEFAULT_NEWS_QUERY);
  } else if (props.activeSubTab === 'ai-consultant') {
    await loadChatSessions();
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
                            <a v-for="(link, idx) in newsLinks" :key="idx" :href="link.url || '#'" target="_blank" rel="noopener noreferrer"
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
                     <div v-if="chatSessions.length === 0" class="py-20 text-center opacity-10 flex flex-col items-center gap-2">
                        <MessageSquare :size="24" />
                        <span class="text-[9px] font-black uppercase tracking-widest">暂无记录</span>
                     </div>
                     <button 
                        v-for="session in chatSessions" 
                        :key="session.id"
                        @click="loadSessionMessages(session)"
                        :class="['w-full text-left p-4 rounded-2xl text-xs font-bold transition-all hover:bg-white/5', 
                                 currentSessionId === session.id ? 'bg-blue-500/10 opacity-100' : 'opacity-60 hover:opacity-100']">
                        <div class="truncate">{{ session.title }}</div>
                        <div class="text-[9px] opacity-40 mt-1">{{ session.lastMessageTime }}</div>
                     </button>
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
                <div v-else class="max-w-4xl mx-auto space-y-6 py-10">
                   <div v-for="(msg, idx) in chatHistory" :key="idx" :class="['flex gap-6 group animate-fade-in', msg.role === 'user' ? 'justify-end' : 'justify-start']">
                      <!-- AI Avatar (Left) -->
                      <div v-if="msg.role === 'ai'" class="w-12 h-12 rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 text-white flex items-center justify-center shrink-0 shadow-lg shadow-blue-500/30 mt-1">
                         <Bot :size="20" />
                      </div>

                      <!-- Message Bubble -->
                      <div :class="['max-w-[75%] space-y-1', msg.role === 'user' ? 'items-end' : 'items-start']">
                         <!-- Role Label -->
                         <div :class="['flex items-center gap-2 text-[9px] font-black uppercase tracking-widest opacity-40', msg.role === 'user' ? 'justify-end' : 'justify-start']">
                            <User v-if="msg.role === 'user'" :size="10" />
                            <span>{{ msg.role === 'user' ? '您' : 'AI 助手' }}</span>
                         </div>

                         <!-- Message Content -->
                         <div :class="[
                            'text-[15px] leading-[1.7] font-medium tracking-wide transition-all',
                            msg.role === 'user' 
                              ? (currentTheme === 'snow' 
                                  ? 'p-4 rounded-[1.5rem] rounded-tr-md bg-gradient-to-br from-blue-500 to-blue-600 text-white shadow-lg shadow-blue-500/20' 
                                  : 'p-4 rounded-[1.5rem] rounded-tr-md bg-gradient-to-br from-blue-500 to-indigo-600 text-white shadow-lg shadow-blue-500/20') 
                              : (currentTheme === 'snow' 
                                  ? 'p-5 rounded-[1.5rem] rounded-tl-md bg-white border-2 border-slate-200 text-slate-800 shadow-lg' 
                                  : 'p-5 rounded-[1.5rem] rounded-tl-md bg-white/5 backdrop-blur-sm border border-white/10 text-slate-100 shadow-lg')
                         ]">
                            <VueMarkdown v-if="msg.role === 'ai'" :source="msg.content" />
                            <span v-else>{{ msg.content }}</span>
                         </div>

                         <!-- AI Actions -->
                         <div v-if="msg.role === 'ai'" class="flex items-center gap-6 px-2 opacity-0 group-hover:opacity-60 transition-all">
                            <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500 transition-colors">
                               <ThumbsUp :size="11" /> 有用
                            </button>
                            <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500 transition-colors group/retry">
                               <RotateCcw :size="11" class="group-hover/retry:rotate-180 transition-transform duration-500" /> 重试
                            </button>
                            <button class="text-[9px] font-black uppercase tracking-widest flex items-center gap-2 hover:text-blue-500 transition-colors">
                               <Share2 :size="11" /> 分享
                            </button>
                         </div>
                      </div>

                      <!-- User Avatar (Right) -->
                      <div v-if="msg.role === 'user'" class="w-12 h-12 rounded-2xl bg-gradient-to-br from-slate-600 to-slate-700 text-white flex items-center justify-center shrink-0 shadow-lg shadow-slate-500/30 mt-1">
                         <User :size="20" />
                      </div>
                   </div>

                   <!-- Generation Pulse -->
                   <div v-if="isProcessing" class="flex gap-6 opacity-60 animate-fade-in">
                      <div class="w-12 h-12 rounded-2xl bg-gradient-to-br from-blue-500 to-indigo-600 flex items-center justify-center animate-pulse shadow-lg shadow-blue-500/30">
                         <Sparkles :size="20" class="text-white" />
                      </div>
                      <div class="space-y-3 py-3 flex-1 max-w-md">
                         <div class="h-2 w-full bg-blue-500/20 rounded-full animate-pulse"></div>
                         <div class="h-2 w-5/6 bg-blue-500/20 rounded-full animate-pulse delay-75"></div>
                         <div class="h-2 w-4/6 bg-blue-500/20 rounded-full animate-pulse delay-150"></div>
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
