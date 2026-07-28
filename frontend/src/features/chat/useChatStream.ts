import { useCallback, useEffect, useRef, useState } from 'react';
import { ChatAPI, type ChatQueryPayload, type Message, type MessageMetadata } from '../../api/chat';

interface UseChatStreamOptions {
  onSessionCreated?: (sessionId: string) => void;
  onUnauthorized?: () => void;
  onError?: (message: string) => void;
}

const parseMessageMetadata = (metadataJson?: string): MessageMetadata => {
  if (!metadataJson) {
    return {};
  }
  try {
    return JSON.parse(metadataJson) as MessageMetadata;
  } catch {
    return {};
  }
};

export function useChatStream({ onSessionCreated, onUnauthorized, onError }: UseChatStreamOptions = {}) {
  const [messages, setMessages] = useState<Message[]>([]);
  const [isLoading, setIsLoading] = useState(false);
  const [isLoadingMessages, setIsLoadingMessages] = useState(false);
  const abortControllerRef = useRef<AbortController | null>(null);
  const isSubmittingRef = useRef(false);

  useEffect(() => {
    return () => {
      abortControllerRef.current?.abort();
    };
  }, []);

  const loadMessages = useCallback(async (sessionId: string) => {
    setIsLoadingMessages(true);
    try {
      const response = await ChatAPI.getMessages(sessionId);
      setMessages(
        response.data.map((msg) => {
          const metadata = parseMessageMetadata(msg.metadataJson);
          return {
            role: msg.role,
            content: msg.content,
            status: msg.status ?? 'complete',
            sourceType: metadata.sourceType,
            scene: metadata.scene,
            kbId: metadata.kbId,
            traceId: metadata.traceId,
            rewrittenQuery: metadata.rewrittenQuery,
            citations: metadata.citations,
            retrievedChunks: metadata.retrievedChunks,
            verification: metadata.verification,
          };
        }) as Message[],
      );
    } catch (err) {
      console.error('Failed to fetch messages', err);
      onError?.('Failed to load messages');
    } finally {
      setIsLoadingMessages(false);
    }
  }, [onError]);

  const updateLastAssistantMessage = useCallback((updater: (last: Message) => Message) => {
    setMessages((prev) => {
      if (prev.length === 0) {
        return prev;
      }
      const next = [...prev];
      next[next.length - 1] = updater(next[next.length - 1]);
      return next;
    });
  }, []);

  const send = useCallback(async (payload: ChatQueryPayload) => {
    if (!payload.message.trim() || isSubmittingRef.current) {
      return;
    }

    isSubmittingRef.current = true;
    setMessages((prev) => [
      ...prev,
      {
        role: 'user',
        content: payload.message,
        status: 'complete',
        sourceType: payload.kbId ? 'rag' : 'chat',
        scene: payload.scene,
        kbId: payload.kbId ?? undefined,
      },
      { role: 'assistant', content: '', status: 'complete' },
    ]);
    setIsLoading(true);

    const abortController = new AbortController();
    abortControllerRef.current = abortController;

    try {
      await ChatAPI.streamChat(
        payload,
        {
          onUpdate: (accumulatedContent, metadata, verification) => {
            updateLastAssistantMessage((last) => ({
              ...last,
              content: accumulatedContent,
              sourceType: metadata?.sourceType ?? last.sourceType,
              scene: metadata?.scene ?? last.scene,
              kbId: metadata?.kbId ?? last.kbId,
              traceId: metadata?.traceId ?? last.traceId,
              rewrittenQuery: metadata?.rewrittenQuery ?? last.rewrittenQuery,
              citations: metadata?.citations ?? last.citations,
              retrievedChunks: metadata?.retrievedChunks ?? last.retrievedChunks,
              verification: verification ?? last.verification,
            }));
          },
          onSession: (sessionId) => {
            onSessionCreated?.(sessionId);
          },
        },
        abortController.signal,
      );
    } catch (err: unknown) {
      if (err instanceof DOMException && err.name === 'AbortError') {
        updateLastAssistantMessage((last) => ({ ...last, status: 'aborted' }));
        return;
      }
      const message = err instanceof Error ? err.message : String(err ?? 'Unknown error');
      console.error('Error:', message);
      if (message === 'Unauthorized') {
        onUnauthorized?.();
        return;
      }
      updateLastAssistantMessage((last) => ({ ...last, status: 'error' }));
      onError?.(message || 'Error: Failed to get response.');
    } finally {
      setIsLoading(false);
      abortControllerRef.current = null;
      isSubmittingRef.current = false;
    }
  }, [onSessionCreated, onUnauthorized, onError, updateLastAssistantMessage]);

  const stop = useCallback(() => {
    abortControllerRef.current?.abort();
  }, []);

  const reset = useCallback(() => {
    setMessages([]);
  }, []);

  return {
    messages,
    setMessages,
    isLoading,
    isLoadingMessages,
    loadMessages,
    send,
    stop,
    reset,
  };
}
