import api from './http';
import type { ApiResponse } from './types';

export interface AiChatMessageVO {
  id: number;
  role: 'user' | 'ai';
  content: string;
  createTime: string;
}

export interface AiChatSessionVO {
  id: number;
  title: string;
  lastMessageTime: string;
  messages?: AiChatMessageVO[];
}

export interface AiChatAskRequest {
  sessionId?: number;
  content: string;
}

export interface AiChatAskResponse {
  sessionId: number;
  userMessage: AiChatMessageVO;
  aiMessage: AiChatMessageVO;
}

export async function listChatSessions() {
  const { data } = await api.get<ApiResponse<AiChatSessionVO[]>>('/api/ai-chat/sessions');
  return data.data;
}

export async function askAiChat(request: AiChatAskRequest) {
  const { data } = await api.post<ApiResponse<AiChatAskResponse>>('/api/ai-chat/ask', request);
  return data.data;
}
