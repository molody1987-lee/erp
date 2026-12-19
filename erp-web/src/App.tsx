import { useEffect, useRef, useState } from 'react';
import { diagnose, extractOrderNo } from './api';
import { loadConversations, saveConversations } from './storage';
import type { ChatMessage, Conversation } from './types';
import { Composer } from './components/Composer';
import { DiagnosisCard } from './components/DiagnosisCard';

const EXAMPLES = [
  'PO-104 货物到仓了吗？',
  'PO-105 入库是不是被拒了？',
  'PO-102 订单还没发货，卡在哪？',
  'PO-001 这个订单到货了吗？',
];

const PENDING_STAGES = ['解析意图', '调度工具', '规则判定', '门禁校验', '生成结论'];

function newId(): string {
  return `${Date.now()}-${Math.random().toString(36).slice(2, 8)}`;
}

function makeTitle(text: string): string {
  const clean = text.replace(/\s+/g, ' ').trim();
  return clean.length > 18 ? `${clean.slice(0, 18)}…` : clean;
}

function formatTime(timestamp: number): string {
  const date = new Date(timestamp);
  const now = new Date();
  if (date.toDateString() === now.toDateString()) {
    return date.toLocaleTimeString('zh-CN', { hour: '2-digit', minute: '2-digit' });
  }
  return `${date.getMonth() + 1}月${date.getDate()}日`;
}

function createConversation(title: string, messages: ChatMessage[] = []): Conversation {
  return {
    id: newId(),
    title,
    createdAt: Date.now(),
    updatedAt: Date.now(),
    messages,
  };
}

function AssistantText({ text, animate }: { text: string; animate: boolean }) {
  const [shown, setShown] = useState(animate ? '' : text);

  useEffect(() => {
    if (!animate) {
      setShown(text);
      return;
    }
    let index = 0;
    setShown('');
    const timer = window.setInterval(() => {
      index = Math.min(index + 2, text.length);
      setShown(text.slice(0, index));
      if (index >= text.length) {
        window.clearInterval(timer);
      }
    }, 20);
    return () => window.clearInterval(timer);
  }, [text, animate]);

  const typing = shown.length < text.length;
  return (
    <p className="answer">
      {shown}
      {typing && <span className="caret" />}
    </p>
  );
}

function PendingIndicator() {
  const [stage, setStage] = useState(0);

  useEffect(() => {
    const timer = window.setInterval(() => {
      setStage((current) => (current + 1) % PENDING_STAGES.length);
    }, 380);
    return () => window.clearInterval(timer);
  }, []);

  return (
    <div className="msg assistant">
      <div className="avatar">AI</div>
      <div className="msg-body">
        <div className="pending">
          <span className="dots">
            <i />
            <i />
            <i />
          </span>
          <span>{PENDING_STAGES[stage]}…</span>
        </div>
      </div>
    </div>
  );
}

export default function App() {
  const [conversations, setConversations] = useState<Conversation[]>(loadConversations);
  const [activeId, setActiveId] = useState<string>(() => conversations[0]?.id ?? '');
  const [loading, setLoading] = useState(false);
  const [theme, setTheme] = useState<'light' | 'dark'>(() =>
    window.localStorage.getItem('erp-theme') === 'dark' ? 'dark' : 'light',
  );
  const scrollRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    saveConversations(conversations);
  }, [conversations]);

  useEffect(() => {
    document.documentElement.dataset.theme = theme;
    window.localStorage.setItem('erp-theme', theme);
  }, [theme]);

  const activeConversation = conversations.find((item) => item.id === activeId) ?? null;
  const messages = activeConversation?.messages ?? [];
  const sortedConversations = [...conversations].sort((a, b) => b.updatedAt - a.updatedAt);

  useEffect(() => {
    const el = scrollRef.current;
    if (el) {
      el.scrollTop = el.scrollHeight;
    }
  }, [messages.length, loading, activeId]);

  const appendMessage = (conversationId: string, message: ChatMessage) => {
    setConversations((list) =>
      list.map((item) => {
        if (item.id !== conversationId) {
          return item;
        }
        const isFirstUserMessage = message.role === 'user' && item.messages.length === 0;
        return {
          ...item,
          title: isFirstUserMessage ? makeTitle(message.text) : item.title,
          updatedAt: Date.now(),
          messages: [...item.messages, message],
        };
      }),
    );
  };

  const send = async (raw: string) => {
    const question = raw.trim();
    if (!question || loading) {
      return;
    }

    const existing = conversations.find((item) => item.id === activeId);
    let conversationId = activeId;
    if (!existing) {
      const created = createConversation('新对话');
      conversationId = created.id;
      setConversations((list) => [created, ...list]);
      setActiveId(created.id);
    }

    appendMessage(conversationId, { id: newId(), role: 'user', text: question });

    const orderNo = extractOrderNo(question);
    if (!orderNo) {
      appendMessage(conversationId, {
        id: newId(),
        role: 'assistant',
        text: '',
        error: '没有识别到订单号。请在问题里带上单号，例如「PO-104 货物到仓了吗？」',
      });
      return;
    }

    setLoading(true);
    try {
      const result = await diagnose(orderNo, question);
      appendMessage(conversationId, {
        id: newId(),
        role: 'assistant',
        text: result.conclusion,
        result,
        animate: true,
      });
    } catch (error) {
      appendMessage(conversationId, {
        id: newId(),
        role: 'assistant',
        text: '',
        error: error instanceof Error ? error.message : '请求失败',
      });
    } finally {
      setLoading(false);
    }
  };

  const startNewChat = () => {
    const current = conversations.find((item) => item.id === activeId);
    if (current && current.messages.length === 0) {
      return;
    }
    const created = createConversation('新对话');
    setConversations((list) => [created, ...list]);
    setActiveId(created.id);
  };

  const switchTo = (id: string) => {
    if (id === activeId) {
      return;
    }
    setActiveId(id);
    setConversations((list) =>
      list.map((item) =>
        item.id === id && item.messages.some((message) => message.animate)
          ? { ...item, messages: item.messages.map((message) => ({ ...message, animate: false })) }
          : item,
      ),
    );
  };

  const removeConversation = (id: string) => {
    const next = conversations.filter((item) => item.id !== id);
    setConversations(next);
    if (id === activeId) {
      setActiveId(next[0]?.id ?? '');
    }
  };

  return (
    <div className="layout">
      <aside className="sidebar">
        <div className="brand">
          <span className="logo">E</span>
          <div>
            <strong>ERP 诊断助手</strong>
            <small>Delivery Diagnosis</small>
          </div>
        </div>

        <button type="button" className="new-chat" onClick={startNewChat}>
          + 新对话
        </button>

        <p className="section-label">最近对话</p>
        <div className="conversations">
          {sortedConversations.length === 0 && <p className="conv-empty">暂无历史对话</p>}
          {sortedConversations.map((item) => (
            <div
              key={item.id}
              role="button"
              tabIndex={0}
              className={`conv${item.id === activeId ? ' active' : ''}`}
              onClick={() => switchTo(item.id)}
              onKeyDown={(event) => {
                if (event.key === 'Enter' || event.key === ' ') {
                  event.preventDefault();
                  switchTo(item.id);
                }
              }}
            >
              <span className="conv-title">{item.title}</span>
              <span className="conv-meta">{formatTime(item.updatedAt)}</span>
              <button
                type="button"
                className="conv-del"
                aria-label="删除对话"
                onClick={(event) => {
                  event.stopPropagation();
                  removeConversation(item.id);
                }}
              >
                ×
              </button>
            </div>
          ))}
        </div>

        <div className="sidebar-foot">
          <button type="button" className="theme-toggle" onClick={() => setTheme(theme === 'dark' ? 'light' : 'dark')}>
            {theme === 'dark' ? '浅色模式' : '深色模式'}
          </button>
          <small>四节点 Workflow · 只读工具</small>
        </div>
      </aside>

      <main className="main">
        <header className="topbar">
          <span className="status-dot" />
          <strong>{activeConversation?.title ?? 'ERP 到货异常诊断'}</strong>
          <span className="tag">workflow</span>
        </header>

        <div className="scroll" ref={scrollRef}>
          <div className="thread">
            {messages.length === 0 && (
              <div className="empty">
                <h1>今天想排查哪个订单？</h1>
                <p>输入订单号和问题，我会依次查订单、物流、仓库、供应商，给出根因与处置建议。</p>
                <div className="empty-grid">
                  {EXAMPLES.map((example) => (
                    <button key={example} type="button" onClick={() => send(example)}>
                      {example}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {messages.map((message) =>
              message.role === 'user' ? (
                <div key={message.id} className="msg user">
                  <div className="bubble">{message.text}</div>
                </div>
              ) : (
                <div key={message.id} className="msg assistant">
                  <div className="avatar">AI</div>
                  <div className="msg-body">
                    {message.error && <div className="error">{message.error}</div>}
                    {message.result && (
                      <>
                        <AssistantText text={message.text} animate={Boolean(message.animate)} />
                        <DiagnosisCard result={message.result} />
                      </>
                    )}
                  </div>
                </div>
              ),
            )}

            {loading && <PendingIndicator />}
          </div>
        </div>

        <div className="composer-wrap">
          <Composer disabled={loading} onSend={send} />
          <p className="disclaimer">诊断结果仅供参考，所有处置动作均需人工确认。</p>
        </div>
      </main>
    </div>
  );
}
