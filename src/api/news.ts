import api from './http';
import type { ApiResponse, SmartNewsData } from './types';

export async function fetchSmartNews(query?: string) {
  const { data } = await api.get<ApiResponse<SmartNewsData>>('/api/news', { params: query ? { query } : undefined });
  return data.data;
}

export async function streamSmartNews(query: string, onMessage: (payload: { type: string; content: string; data?: SmartNewsData }) => void, sessionId?: string) {
  const token = localStorage.getItem('jw_token');
  const response = await fetch('/api/news/stream', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
    },
    body: JSON.stringify({ query, sessionId }),
  });
  if (!response.body) {
    throw new Error('流式响应不可用');
  }
  const reader = response.body.getReader();
  const decoder = new TextDecoder('utf-8');
  let buffer = '';
  while (true) {
    const { done, value } = await reader.read();
    if (done) break;
    buffer += decoder.decode(value, { stream: true });
    const chunks = buffer.split('\n\n');
    buffer = chunks.pop() || '';
    for (const chunk of chunks) {
      const line = chunk.split('\n').find(item => item.startsWith('data:'));
      if (!line) continue;
      const payload = JSON.parse(line.slice(5).trim());
      onMessage(payload);
      if (payload.type === 'end') {
        return;
      }
    }
  }
}
