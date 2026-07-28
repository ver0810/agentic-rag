import type { RagCitation, RagRetrievedChunk } from './knowledge';
import axios from 'axios';

export interface MessageVerification {
  faithful: boolean;
  score: number;
  reason: string;
}

export type MessageStatus = 'complete' | 'aborted' | 'error';

export interface MessageMetadata {
  sourceType?: 'rag' | 'chat';
  scene?: string;
  kbId?: string;
  traceId?: string;
  rewrittenQuery?: string;
  citations?: RagCitation[];
  retrievedChunks?: RagRetrievedChunk[];
  verification?: MessageVerification;
}

export interface Message {
  role: 'user' | 'assistant';
  content: string;
  status?: MessageStatus;
  sourceType?: 'rag' | 'chat';
  scene?: string;
  kbId?: string;
  traceId?: string;
  rewrittenQuery?: string;
  citations?: RagCitation[];
  retrievedChunks?: RagRetrievedChunk[];
  verification?: MessageVerification;
}

export interface ChatMessageResponse {
  conversationId: string;
  userId: string;
  role: 'user' | 'assistant';
  content: string;
  status?: MessageStatus;
  metadataJson?: string;
}

export interface Conversation {
  conversationId: string;
  title: string;
  lastTime: string;
}

export interface ChatResult {
  conversationId?: string;
  answer: string;
  sourceType: 'rag' | 'chat';
  scene?: string;
  kbId?: string;
  traceId?: string;
  rewrittenQuery?: string;
  citations: RagCitation[];
  retrievedChunks: RagRetrievedChunk[];
}

export interface ChatQueryPayload {
  message: string;
  conversationId?: string | null;
  scene?: string;
  kbId?: string | null;
}

export interface StreamCallbacks {
  onUpdate?: (text: string, metadata?: ChatResult, verification?: MessageVerification) => void;
  onSession?: (conversationId: string) => void;
}

const getAuthHeaders = () => {
  const token = localStorage.getItem('token');
  const userId = localStorage.getItem('userId');
  return {
    'Authorization': `Bearer ${token || ''}`,
    'X-User-Id': userId || ''
  };
};

export const ChatAPI = {
  getSessions: () => axios.get<Conversation[]>('/chat/sessions'),

  getMessages: (conversationId: string) =>
    axios.get<ChatMessageResponse[]>(`/chat/sessions/${conversationId}/messages`),

  queryChat: (payload: ChatQueryPayload) =>
    axios.post<ChatResult>('/chat/query', payload),

  renameSession: (conversationId: string, title: string) =>
    axios.patch(`/chat/sessions/${conversationId}`, { title }),

  deleteSession: (conversationId: string) =>
    axios.delete(`/chat/sessions/${conversationId}`),

  streamChat: async (
    payload: ChatQueryPayload,
    callbacks: StreamCallbacks,
    signal?: AbortSignal
  ) => {
    const response = await fetch('/chat/stream', {
      method: 'POST',
      headers: {
        ...getAuthHeaders(),
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        message: payload.message,
        conversationId: payload.conversationId ?? null,
        scene: payload.scene ?? null,
        kbId: payload.kbId ?? null
      }),
      signal
    });

    if (response.status === 401) {
      throw new Error('Unauthorized');
    }

    if (!response.ok) {
      const errorText = await response.text().catch(() => '');
      throw new Error(`Failed to fetch (${response.status}): ${errorText}`);
    }

    const reader = response.body?.getReader();
    if (!reader) throw new Error('No reader');

    const decoder = new TextDecoder();
    let done = false;
    let accumulatedContent = '';
    let currentMetadata: ChatResult | undefined;
    let buffer = '';

    while (!done) {
      const { value, done: doneReading } = await reader.read();
      done = doneReading;
      if (done) break;

      buffer += decoder.decode(value, { stream: true });
      const events = buffer.split('\n\n');
      buffer = events.pop() || '';

      for (const event of events) {
        const dataLines: string[] = [];
        for (const line of event.split('\n')) {
          if (line.startsWith('data:')) {
            dataLines.push(line.substring(5).trim());
          }
        }
        if (dataLines.length === 0) continue;

        const dataStr = dataLines.join('\n');
        if (!dataStr) continue;

        let parsed: { type?: string; data?: any };
        try {
          parsed = JSON.parse(dataStr);
        } catch (e) {
          console.warn('Failed to parse SSE event:', e, dataStr);
          continue;
        }

        if (parsed.type === 'session') {
          callbacks.onSession?.(parsed.data);
        } else if (parsed.type === 'metadata') {
          currentMetadata = parsed.data;
          callbacks.onUpdate?.(accumulatedContent, currentMetadata);
        } else if (parsed.type === 'chunk') {
          accumulatedContent += parsed.data;
          callbacks.onUpdate?.(accumulatedContent, currentMetadata);
        } else if (parsed.type === 'verification') {
          callbacks.onUpdate?.(accumulatedContent, currentMetadata, parsed.data);
        } else if (parsed.type === 'error') {
          throw new Error(parsed.data || 'Stream error');
        } else if (parsed.type === 'done') {
          done = true;
        }
      }
    }

    return accumulatedContent;
  }
};
