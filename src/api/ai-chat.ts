import api from './http';
import type { ApiResponse } from './types';

export interface AiChatMessage {
  id: number;
  role: 'ai' | 'user';
  content: string;
  createTime?: string | null;
}

export interface AiChatSession {
  id: number;
  title: string;
  lastMessageTime?: string | null;
  messages: AiChatMessage[];
}

export interface AiChatAskResponse {
  sessionId: number;
  userMessage: AiChatMessage;
  aiMessage: AiChatMessage;
}

export async function fetchAiChatSessions() {
  const { data } = await api.get<ApiResponse<AiChatSession[]>>('/api/ai-chat/sessions');
  return data.data;
}

export async function askAiChat(payload: { sessionId?: number | null; content: string }) {
  const { data } = await api.post<ApiResponse<AiChatAskResponse>>('/api/ai-chat/ask', payload);
  return data.data;
}
