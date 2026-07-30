import { useCallback, useState } from 'react';
import { ChatAPI } from '../../api/chat';
import type { ChatSessionItem } from './types';

interface UseChatSessionsOptions {
  onError?: (message: string) => void;
}

export function useChatSessions({ onError }: UseChatSessionsOptions = {}) {
  const [recentChats, setRecentChats] = useState<ChatSessionItem[]>([]);
  const [currentSessionId, setCurrentSessionIdState] = useState<string | null>(null);

  const fetchSessions = useCallback(async () => {
    try {
      const response = await ChatAPI.getSessions();
      setRecentChats(
        response.data.map((item) => ({
          sessionId: item.conversationId,
          chatTitle: item.title,
        })),
      );
    } catch (err) {
      console.error('Failed to fetch sessions', err);
      onError?.('Failed to load sessions');
    }
  }, [onError]);

  const setCurrentSessionId = useCallback((sessionId: string | null) => {
    setCurrentSessionIdState(sessionId);
  }, []);

  const startNewChat = useCallback(() => {
    setCurrentSessionIdState(null);
  }, []);

  const adoptSession = useCallback((sessionId: string) => {
    setCurrentSessionIdState(sessionId);
    void fetchSessions();
  }, [fetchSessions]);

  const renameSession = useCallback(async (sessionId: string, title: string) => {
    const previous = recentChats;
    setRecentChats((prev) =>
      prev.map((chat) => (chat.sessionId === sessionId ? { ...chat, chatTitle: title } : chat)),
    );
    try {
      await ChatAPI.renameSession(sessionId, title);
    } catch (err) {
      console.error('Failed to rename session', err);
      setRecentChats(previous);
      onError?.('Failed to rename session');
      throw err;
    }
  }, [recentChats, onError]);

  const deleteSession = useCallback(async (sessionId: string) => {
    const previous = recentChats;
    setRecentChats((prev) => prev.filter((chat) => chat.sessionId !== sessionId));
    if (currentSessionId === sessionId) {
      setCurrentSessionIdState(null);
    }
    try {
      await ChatAPI.deleteSession(sessionId);
    } catch (err) {
      console.error('Failed to delete session', err);
      setRecentChats(previous);
      onError?.('Failed to delete session');
      throw err;
    }
  }, [recentChats, currentSessionId, onError]);

  return {
    recentChats,
    currentSessionId,
    setCurrentSessionId,
    fetchSessions,
    startNewChat,
    adoptSession,
    renameSession,
    deleteSession,
  };
}
