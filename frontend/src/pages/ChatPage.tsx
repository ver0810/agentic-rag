import { Suspense, useEffect, useRef, useState, type FormEvent, memo, useCallback, useMemo, lazy } from 'react';
import axios from 'axios';
import { useNavigate } from 'react-router-dom';
import { ArrowDown } from 'lucide-react';
import { FeedbackAPI } from '../api/feedback';
import { KnowledgeAPI, type KnowledgeBase, type RagCitation } from '../api/knowledge';
import ChatSidebar from '../features/chat/ChatSidebar';
import ChatHeader from '../features/chat/ChatHeader';
import ChatContent from '../features/chat/ChatContent';
import ChatComposer from '../features/chat/ChatComposer';
import CitationPanel from '../features/chat/CitationPanel';
import { useChatSessions } from '../features/chat/useChatSessions';
import { useChatStream } from '../features/chat/useChatStream';
import type {
  AiSettings,
  ConfiguredModelOption,
  ObservabilityTab,
  SidebarTab,
} from '../features/chat/types';
import { clearAuth } from '../utils/auth';

// Lazy components for better code splitting
const AddModelModal = lazy(() => import('../features/settings/AddModelModal'));
const AddKbModal = lazy(() => import('../features/knowledge/AddKbModal'));
const KnowledgeBaseView = lazy(() => import('../features/knowledge/KnowledgeBaseView'));
const ObservabilityView = lazy(() => import('../features/observability/ObservabilityView'));
const EvalView = lazy(() => import('../features/eval/EvalView'));

// Memoized sub-components to prevent unnecessary re-renders
const MemoizedChatSidebar = memo(ChatSidebar);
const MemoizedChatHeader = memo(ChatHeader);
const MemoizedChatContent = memo(ChatContent);
const MemoizedChatComposer = memo(ChatComposer);
const MemoizedCitationPanel = memo(CitationPanel);

export default function ChatPage() {
  const [input, setInput] = useState('');
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [showUserMenu, setShowUserMenu] = useState(false);
  const [showModelMenu, setShowModelMenu] = useState(false);
  const [showSceneMenu, setShowSceneMenu] = useState(false);
  const [modelSearchQuery, setModelSearchQuery] = useState('');
  const [showAddModal, setShowAddModal] = useState(false);
  const [showAddKbModal, setShowAddKbModal] = useState(false);
  const [aiSettings, setAiSettings] = useState<AiSettings | null>(null);
  const [configuredModels, setConfiguredModels] = useState<ConfiguredModelOption[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [activeMenuSessionId, setActiveMenuSessionId] = useState<string | null>(null);
  const [editingSessionId, setEditingSessionId] = useState<string | null>(null);
  const [editingTitle, setEditingTitle] = useState('');
  const [sidebarTab, setSidebarTab] = useState<SidebarTab>('chats');
  const [obsTab, setObsTab] = useState<ObservabilityTab>('trace');
  const [knowledgeBases, setKnowledgeBases] = useState<KnowledgeBase[]>([]);
  const [activeKb, setActiveKb] = useState<KnowledgeBase | null>(null);
  const [selectedKbId, setSelectedKbId] = useState<string | null>(null);
  const [focusedTraceId, setFocusedTraceId] = useState<string | null>(null);
  const [highlightedTraceId, setHighlightedTraceId] = useState<string | null>(null);
  const [feedbackRatings, setFeedbackRatings] = useState<Record<string, number>>({});
  const [isSubmittingFeedback, setIsSubmittingFeedback] = useState(false);
  const [activeCitations, setActiveCitations] = useState<RagCitation[]>([]);
  const [showCitationPanel, setShowCitationPanel] = useState(false);
  const [showScrollButton, setShowScrollButton] = useState(false);

  const messagesEndRef = useRef<HTMLDivElement>(null);
  const scrollContainerRef = useRef<HTMLDivElement>(null);
  const navigate = useNavigate();

  const handleUnauthorized = useCallback(() => {
    clearAuth();
    navigate('/login');
  }, [navigate]);

  const {
    recentChats,
    currentSessionId,
    setCurrentSessionId,
    fetchSessions,
    startNewChat,
    adoptSession,
    renameSession,
    deleteSession,
  } = useChatSessions({ onError: setError });

  const {
    messages,
    isLoading,
    isLoadingMessages,
    loadMessages,
    send,
    stop,
    reset: resetMessages,
  } = useChatStream({
    onSessionCreated: adoptSession,
    onUnauthorized: handleUnauthorized,
    onError: setError,
  });

  const handleScroll = useCallback(() => {
    if (scrollContainerRef.current) {
      const { scrollTop, scrollHeight, clientHeight } = scrollContainerRef.current;
      const isAtBottom = scrollHeight - scrollTop - clientHeight < 100;
      setShowScrollButton(!isAtBottom && scrollTop > 300);
    }
  }, []);

  const scrollToBottom = useCallback(() => {
    messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, []);

  const user = useMemo(() => {
    const userStr = localStorage.getItem('user');
    return userStr ? JSON.parse(userStr) : null;
  }, []);

  const fetchAiSettings = useCallback(async () => {
    try {
      const response = await axios.get('/user/ai-settings');
      setAiSettings(response.data);
    } catch (err) {
      console.error('Failed to fetch AI settings', err);
    }
  }, []);

  const fetchConfiguredModels = useCallback(async () => {
    try {
      const response = await axios.get('/user/ai-settings/options');
      setConfiguredModels(response.data);
    } catch (err) {
      console.error('Failed to fetch configured AI models', err);
    }
  }, []);

  const fetchKnowledgeBases = useCallback(async () => {
    try {
      const response = await KnowledgeAPI.list();
      setKnowledgeBases(Array.isArray(response.data) ? response.data : []);
    } catch (err) {
      console.error('Failed to fetch knowledge bases', err);
      setKnowledgeBases([]);
    }
  }, []);

  const fetchBootstrapData = useCallback(async () => {
    await Promise.allSettled([
      fetchAiSettings(),
      fetchConfiguredModels(),
      fetchSessions(),
      fetchKnowledgeBases(),
    ]);
  }, [fetchAiSettings, fetchConfiguredModels, fetchSessions, fetchKnowledgeBases]);

  useEffect(() => {
    if (!user) {
      return;
    }
    void fetchBootstrapData();
  }, [user, fetchBootstrapData]);

  useEffect(() => {
    if (isLoading) {
      messagesEndRef.current?.scrollIntoView({ behavior: 'auto' });
    } else {
      messagesEndRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, isLoading]);

  useEffect(() => {
    if (!highlightedTraceId) {
      return;
    }
    const target = document.querySelector(`[data-trace-id="${highlightedTraceId}"]`);
    if (target instanceof HTMLElement) {
      target.scrollIntoView({ behavior: 'smooth', block: 'center' });
    }
  }, [messages, highlightedTraceId]);

  const handleCreateSession = useCallback(() => {
    startNewChat();
    resetMessages();
    setInput('');
    setActiveKb(null);
    setSidebarTab('chats');
  }, [startNewChat, resetMessages]);

  const handleSwitchSession = useCallback((sessionId: string) => {
    if (sessionId === currentSessionId) {
      return;
    }
    setActiveKb(null);
    setSidebarTab('chats');
    setFocusedTraceId(null);
    setHighlightedTraceId(null);
    setCurrentSessionId(sessionId);
    void loadMessages(sessionId);
  }, [currentSessionId, setCurrentSessionId, loadMessages]);

  const handleStartRename = useCallback((sessionId: string, currentTitle: string) => {
    setEditingSessionId(sessionId);
    setEditingTitle(currentTitle);
    setActiveMenuSessionId(null);
  }, []);

  const handleInlineRename = useCallback(async (sessionId: string) => {
    const currentTitle = recentChats.find((chat) => chat.sessionId === sessionId)?.chatTitle;
    const nextTitle = editingTitle.trim();

    if (nextTitle && nextTitle !== currentTitle) {
      try {
        await renameSession(sessionId, nextTitle);
      } catch {
      }
    }

    setEditingSessionId(null);
  }, [editingTitle, recentChats, renameSession]);

  const handleDeleteSession = useCallback(async (sessionId: string) => {
    if (!window.confirm('Are you sure you want to delete this chat?')) {
      return;
    }
    try {
      await deleteSession(sessionId);
      if (currentSessionId === sessionId) {
        resetMessages();
      }
    } catch {
    } finally {
      setActiveMenuSessionId(null);
    }
  }, [deleteSession, currentSessionId, resetMessages]);

  const handleDeleteKb = useCallback(async (id: string) => {
    if (!window.confirm('Are you sure you want to delete this Knowledge Base?')) {
      return;
    }
    try {
      await KnowledgeAPI.delete(id);
      if (activeKb?.id === id) {
        setActiveKb(null);
      }
      if (selectedKbId === id) {
        setSelectedKbId(null);
      }
      await fetchKnowledgeBases();
    } catch (err) {
      console.error('Failed to delete KB', err);
      setError('Failed to delete Knowledge Base');
    }
  }, [activeKb, selectedKbId, fetchKnowledgeBases]);

  const handleLogout = useCallback(() => {
    const refreshToken = localStorage.getItem('refreshToken');
    axios
      .post('/user/logout', { refreshToken })
      .catch(() => undefined)
      .finally(() => {
        clearAuth();
        navigate('/login');
      });
  }, [navigate]);

  const handleSwitchModel = useCallback(async (option: ConfiguredModelOption) => {
    try {
      await axios.post('/user/ai-settings/switch', {
        provider: option.provider,
        chatModel: option.chatModel,
        embeddingModel: option.embeddingModel,
      });
      setShowModelMenu(false);
      setModelSearchQuery('');
      await Promise.all([fetchAiSettings(), fetchConfiguredModels()]);
    } catch (err) {
      console.error('Failed to switch AI model', err);
    }
  }, [fetchAiSettings, fetchConfiguredModels]);

  const handleSubmit = useCallback(async (event: FormEvent) => {
    event.preventDefault();
    const nextInput = input.trim();
    if (!nextInput) {
      return;
    }
    setInput('');
    await send({
      message: nextInput,
      conversationId: currentSessionId,
      scene: selectedKbId ? 'rag_qa' : undefined,
      kbId: selectedKbId ?? undefined,
    });
  }, [input, currentSessionId, selectedKbId, send]);

  const openSettingsModal = useCallback(() => {
    setShowAddModal(true);
    setShowUserMenu(false);
    setShowModelMenu(false);
  }, []);

  const selectSidebarTab = useCallback((tab: SidebarTab) => {
    setSidebarTab(tab);
    if (tab === 'observability') {
      setActiveKb(null);
    } else {
      setFocusedTraceId(null);
    }
  }, []);

  const selectKnowledgeBase = useCallback((kb: KnowledgeBase) => {
    setSidebarTab('knowledge');
    setActiveKb(kb);
  }, []);

  const selectSceneKb = useCallback((kbId: string | null) => {
    setSelectedKbId(kbId);
    setShowSceneMenu(false);
  }, []);

  const handleTraceClick = useCallback((traceId: string) => {
    setFocusedTraceId(traceId);
    setActiveKb(null);
    setSidebarTab('observability');
    setObsTab('trace');
  }, []);

  const handleCitationClick = useCallback((citations: RagCitation[]) => {
    setActiveCitations(citations);
    setShowCitationPanel(true);
  }, []);

  const handleOpenConversationFromTrace = useCallback(async (conversationId: string, traceId?: string) => {
    setActiveKb(null);
    setSidebarTab('chats');
    setObsTab('trace');
    setFocusedTraceId(null);
    setCurrentSessionId(conversationId);
    setHighlightedTraceId(traceId ?? null);
    await loadMessages(conversationId);
  }, [setCurrentSessionId, loadMessages]);

  const handleSubmitFeedback = useCallback(async (payload: {
    traceId: string;
    kbId?: string;
    query: string;
    answer: string;
    rating: number;
  }) => {
    setIsSubmittingFeedback(true);
    try {
      await FeedbackAPI.submit(payload);
      setFeedbackRatings((prev) => ({
        ...prev,
        [payload.traceId]: payload.rating,
      }));
    } catch (err) {
      console.error('Failed to submit feedback', err);
      setError('Failed to submit feedback');
    } finally {
      setIsSubmittingFeedback(false);
    }
  }, []);

  const handleModelSearchChange = useCallback((value: string) => setModelSearchQuery(value), []);
  const handleToggleModelMenu = useCallback(() => {
    if (showModelMenu) setModelSearchQuery('');
    setShowModelMenu(prev => !prev);
    setShowSceneMenu(false);
  }, [showModelMenu]);
  const handleCloseModelMenu = useCallback(() => {
    setModelSearchQuery('');
    setShowModelMenu(false);
  }, []);
  const handleToggleSceneMenu = useCallback(() => {
    setShowSceneMenu(prev => !prev);
    setShowModelMenu(false);
  }, []);
  const handleCloseSceneMenu = useCallback(() => setShowSceneMenu(false), []);
  const handleToggleUserMenu = useCallback(() => setShowUserMenu(prev => !prev), []);
  const handleCloseUserMenu = useCallback(() => setShowUserMenu(false), []);
  const handleSetSidebarOpen = useCallback((open: boolean) => setSidebarOpen(open), []);

  return (
    <div className="flex h-screen bg-white text-[#171717] font-sans selection:bg-[#E5E5E5] overflow-hidden">
      <Suspense fallback={null}>
        {showAddModal && (
          <AddModelModal
            isOpen={showAddModal}
            onClose={() => setShowAddModal(false)}
            onSuccess={() => {
              void Promise.all([fetchAiSettings(), fetchConfiguredModels()]);
            }}
          />
        )}
        {showAddKbModal && (
          <AddKbModal
            isOpen={showAddKbModal}
            onClose={() => setShowAddKbModal(false)}
            onSuccess={() => {
              void fetchKnowledgeBases();
            }}
          />
        )}
      </Suspense>

      {error ? (
        <div className="fixed top-4 right-4 z-50 bg-red-50 border border-red-200 text-red-700 px-4 py-3 rounded-lg shadow-lg flex items-center gap-2">
          <span className="text-sm">{error}</span>
          <button onClick={() => setError(null)} className="text-red-500 hover:text-red-700">
            <span className="sr-only">Close</span>
            x
          </button>
        </div>
      ) : null}

      <MemoizedChatSidebar
        sidebarOpen={sidebarOpen}
        sidebarTab={sidebarTab}
        obsTab={obsTab}
        recentChats={recentChats}
        currentSessionId={currentSessionId}
        activeKb={activeKb}
        knowledgeBases={knowledgeBases}
        editingSessionId={editingSessionId}
        editingTitle={editingTitle}
        activeMenuSessionId={activeMenuSessionId}
        showUserMenu={showUserMenu}
        user={user}
        onToggleSidebarTab={selectSidebarTab}
        onSelectObsTab={setObsTab}
        onCreateSession={handleCreateSession}
        onSwitchSession={handleSwitchSession}
        onStartRename={handleStartRename}
        onCommitRename={handleInlineRename}
        onEditTitleChange={setEditingTitle}
        onDeleteSession={handleDeleteSession}
        onToggleSessionMenu={setActiveMenuSessionId}
        onCreateKb={() => setShowAddKbModal(true)}
        onSelectKb={selectKnowledgeBase}
        onOpenSettings={openSettingsModal}
        onToggleUserMenu={handleToggleUserMenu}
        onCloseUserMenu={handleCloseUserMenu}
        onLogout={handleLogout}
      />

      <main className="flex-1 flex flex-col relative h-full min-w-0">
        <MemoizedChatHeader
          sidebarOpen={sidebarOpen}
          showModelMenu={showModelMenu}
          showSceneMenu={showSceneMenu}
          modelSearchQuery={modelSearchQuery}
          aiSettings={aiSettings}
          configuredModels={configuredModels}
          selectedKbId={selectedKbId}
          knowledgeBases={knowledgeBases}
          onToggleSidebar={handleSetSidebarOpen}
          onToggleModelMenu={handleToggleModelMenu}
          onCloseModelMenu={handleCloseModelMenu}
          onToggleSceneMenu={handleToggleSceneMenu}
          onCloseSceneMenu={handleCloseSceneMenu}
          onModelSearchChange={handleModelSearchChange}
          onSwitchModel={handleSwitchModel}
          onOpenSettings={openSettingsModal}
          onSelectSceneKb={selectSceneKb}
        />

        <div
          ref={scrollContainerRef}
          onScroll={handleScroll}
          className="flex-1 overflow-y-auto scrollbar-hide pt-4 relative"
        >
          <Suspense fallback={<ContentFallback />}>
            {sidebarTab === 'observability' ? (
              obsTab === 'trace' ? (
                <ObservabilityView
                  focusTraceId={focusedTraceId}
                  onOpenConversation={handleOpenConversationFromTrace}
                />
              ) : <EvalView />
            ) : activeKb ? (
              <KnowledgeBaseView kb={activeKb} onDelete={() => void handleDeleteKb(activeKb.id)} />
            ) : (
              <MemoizedChatContent
                isLoadingMessages={isLoadingMessages}
                messages={messages}
                isLoading={isLoading}
                messagesEndRef={messagesEndRef}
                highlightedTraceId={highlightedTraceId}
                feedbackRatings={feedbackRatings}
                isSubmittingFeedback={isSubmittingFeedback}
                onTraceClick={handleTraceClick}
                onCitationClick={handleCitationClick}
                onSubmitFeedback={handleSubmitFeedback}
                onSuggestionClick={setInput}
              />
            )}
          </Suspense>

          {showScrollButton && (
            <div className="absolute bottom-32 left-0 right-0 flex justify-center pointer-events-none">
              <button
                onClick={scrollToBottom}
                className="pointer-events-auto p-2.5 bg-white border border-gray-200 rounded-full shadow-lg text-gray-600 hover:text-black hover:bg-gray-50 transition-all animate-in fade-in zoom-in duration-200"
                title="Scroll to bottom"
              >
                <ArrowDown size={20} strokeWidth={2.5} />
              </button>
            </div>
          )}
        </div>

        {sidebarTab !== 'observability' && !activeKb ? (
          <MemoizedChatComposer
            input={input}
            isLoading={isLoading}
            onInputChange={setInput}
            onSubmit={handleSubmit}
            onStop={stop}
          />
        ) : null}
      </main>

      <MemoizedCitationPanel
        isOpen={showCitationPanel}
        onClose={() => setShowCitationPanel(false)}
        citations={activeCitations}
      />
    </div>
  );
}

function ContentFallback() {
  return (
    <div className="h-full flex items-center justify-center">
      <div className="w-8 h-8 border-2 border-gray-200 border-t-black rounded-full animate-spin" />
    </div>
  );
}
