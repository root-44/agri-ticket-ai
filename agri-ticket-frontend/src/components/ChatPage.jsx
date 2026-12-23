import { useCallback, useEffect, useRef, useState } from 'react';
import { conversationApi, createChatStreamUrl } from '../api';

const PAGE_SIZE = 20;

function formatTime(value) {
  if (!value) return '';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('zh-CN');
}

export default function ChatPage({ token }) {
  const [conversations, setConversations] = useState([]);
  const [selectedId, setSelectedId] = useState(null);
  const [newTitle, setNewTitle] = useState('');
  const [listLoading, setListLoading] = useState(true);
  const [creating, setCreating] = useState(false);
  const [listError, setListError] = useState('');

  const [messages, setMessages] = useState([]);
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [messagesLoading, setMessagesLoading] = useState(false);
  const [error, setError] = useState('');

  const [input, setInput] = useState('');
  const [sending, setSending] = useState(false);
  const [pendingUser, setPendingUser] = useState(null);
  const [streamText, setStreamText] = useState('');

  const eventSourceRef = useRef(null);
  const sendingRef = useRef(false);
  const mountedRef = useRef(true);
  const messageRequestRef = useRef(0);
  const messageListRef = useRef(null);

  const closeStream = useCallback(() => {
    if (eventSourceRef.current) {
      eventSourceRef.current.close();
      eventSourceRef.current = null;
    }
    sendingRef.current = false;
  }, []);

  // 组件卸载时关闭 SSE，并忽略尚未返回的历史消息请求。
  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      messageRequestRef.current += 1;
      closeStream();
    };
  }, [closeStream]);

  const loadConversations = useCallback(async (selectFirst = false) => {
    setListLoading(true);
    setListError('');
    try {
      const data = await conversationApi.list();
      if (!mountedRef.current) return;
      const items = Array.isArray(data) ? data : [];
      setConversations(items);
      if (selectFirst && items.length > 0) {
        setSelectedId((current) => current ?? items[0].id);
      }
    } catch (requestError) {
      if (mountedRef.current) {
        setListError(requestError.message || '会话列表加载失败');
      }
    } finally {
      if (mountedRef.current) setListLoading(false);
    }
  }, []);

  useEffect(() => {
    loadConversations(true);
  }, [loadConversations]);

  const loadMessages = useCallback(async (conversationId, targetPage) => {
    const requestId = ++messageRequestRef.current;
    setMessagesLoading(true);
    setError('');

    try {
      const data = await conversationApi.messages(conversationId, targetPage, PAGE_SIZE);
      if (!mountedRef.current || requestId !== messageRequestRef.current) return;
      setMessages(Array.isArray(data?.records) ? data.records : []);
      setTotal(Number(data?.total) || 0);
      setPage(Number(data?.current) || targetPage);
    } catch (requestError) {
      if (mountedRef.current && requestId === messageRequestRef.current) {
        setError(requestError.message || '历史消息加载失败');
      }
    } finally {
      if (mountedRef.current && requestId === messageRequestRef.current) {
        setMessagesLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    setPendingUser(null);
    setStreamText('');
    setMessages([]);
    setTotal(0);
    setPage(1);
    setError('');

    if (selectedId) {
      loadMessages(selectedId, 1);
    } else {
      messageRequestRef.current += 1;
      setMessagesLoading(false);
    }
  }, [selectedId, loadMessages]);

  useEffect(() => {
    if (messageListRef.current) {
      messageListRef.current.scrollTop = messageListRef.current.scrollHeight;
    }
  }, [messages, pendingUser, streamText]);

  const handleCreate = async (event) => {
    event.preventDefault();
    const title = newTitle.trim();
    if (!title || creating || sending) return;

    setCreating(true);
    setListError('');
    try {
      const created = await conversationApi.create(title);
      if (!created?.id) {
        throw new Error('新建会话响应中缺少会话信息');
      }
      if (!mountedRef.current) return;
      setConversations((current) => [created, ...current]);
      setSelectedId(created.id);
      setNewTitle('');
    } catch (requestError) {
      if (mountedRef.current) {
        setListError(requestError.message || '新建会话失败');
      }
    } finally {
      if (mountedRef.current) setCreating(false);
    }
  };

  const selectConversation = (conversationId) => {
    if (sending || String(conversationId) === String(selectedId)) return;
    setSelectedId(conversationId);
  };

  const handleSend = (event) => {
    event.preventDefault();
    const content = input.trim();

    // 同步发送锁避免状态刷新前连续提交，确保同一时间只有一条 SSE。
    if (!selectedId || !content || sendingRef.current) return;
    if (!token) {
      setError('登录信息缺失，请重新登录');
      return;
    }

    const conversationId = selectedId;
    const currentPage = page;
    sendingRef.current = true;
    setSending(true);
    setInput('');
    setError('');
    setStreamText('');
    setPendingUser({ id: `local-${Date.now()}`, role: 'user', content });

    const source = new EventSource(createChatStreamUrl(conversationId, content, token));
    eventSourceRef.current = source;
    let settled = false;

    const closeCurrentSource = () => {
      source.close();
      if (eventSourceRef.current === source) eventSourceRef.current = null;
      sendingRef.current = false;
    };

    // 普通 message 事件只携带文本片段，按到达顺序直接追加。
    source.onmessage = (streamEvent) => {
      if (!settled && mountedRef.current) {
        setStreamText((current) => current + streamEvent.data);
      }
    };

    source.addEventListener('done', () => {
      if (settled) return;
      settled = true;
      closeCurrentSource();
      if (!mountedRef.current) return;

      setSending(false);
      setPendingUser(null);
      setStreamText('');
      loadMessages(conversationId, currentPage);
    });

    source.addEventListener('error', (streamEvent) => {
      if (settled) return;
      settled = true;
      closeCurrentSource();
      if (!mountedRef.current) return;

      const backendMessage =
        typeof streamEvent.data === 'string' && streamEvent.data.trim()
          ? streamEvent.data
          : '';
      setSending(false);
      setPendingUser(null);
      setInput(content);
      setError(backendMessage || 'AI 回复连接中断，请稍后重试');
    });
  };

  const selectedConversation = conversations.find(
    (item) => String(item.id) === String(selectedId),
  );
  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));

  return (
    <div className="chat-layout">
      <aside className="conversation-panel">
        <div className="panel-heading">
          <div>
            <span className="section-kicker">CONVERSATIONS</span>
            <h2>报修会话</h2>
          </div>
          <button
            type="button"
            className="icon-button"
            title="刷新会话列表"
            aria-label="刷新会话列表"
            onClick={() => loadConversations(false)}
            disabled={listLoading || sending}
          >
            ↻
          </button>
        </div>

        <form className="new-conversation" onSubmit={handleCreate}>
          <input
            value={newTitle}
            onChange={(event) => setNewTitle(event.target.value)}
            placeholder="输入新会话标题"
            aria-label="新会话标题"
            disabled={creating || sending}
            required
          />
          <button
            type="submit"
            className="button button-primary"
            disabled={creating || sending || !newTitle.trim()}
          >
            {creating ? '创建中…' : '新建'}
          </button>
        </form>

        {listError && (
          <div className="notice error-notice compact-notice" role="alert">
            <span>{listError}</span>
            <button type="button" onClick={() => loadConversations(false)}>重试</button>
          </div>
        )}

        <div className="conversation-list">
          {listLoading ? (
            <div className="empty-state small">会话加载中…</div>
          ) : conversations.length === 0 ? (
            <div className="empty-state small">还没有会话，请先新建一个报修会话。</div>
          ) : (
            conversations.map((conversation) => (
              <button
                type="button"
                key={conversation.id}
                className={
                  String(conversation.id) === String(selectedId)
                    ? 'conversation-item active'
                    : 'conversation-item'
                }
                onClick={() => selectConversation(conversation.id)}
                disabled={sending}
              >
                <span>{conversation.title || `会话 #${conversation.id}`}</span>
                {formatTime(conversation.updateTime || conversation.createTime) && (
                  <small>{formatTime(conversation.updateTime || conversation.createTime)}</small>
                )}
              </button>
            ))
          )}
        </div>
      </aside>

      <section className="chat-panel">
        <header className="chat-header">
          <div>
            <span className="section-kicker">AI ASSISTANT</span>
            <h2>{selectedConversation?.title || 'AI 农机报修助手'}</h2>
          </div>
          {selectedId && <span className="status-dot">在线</span>}
        </header>

        {!selectedId ? (
          <div className="empty-state chat-empty">
            <div className="empty-icon">AI</div>
            <h3>从一次故障描述开始</h3>
            <p>新建会话后，描述农机型号、故障现象和出现时间，AI 将协助您报修。</p>
          </div>
        ) : (
          <>
            <div className="history-toolbar">
              <span>共 {total} 条历史消息</span>
              <div className="pagination compact-pagination">
                <button
                  type="button"
                  className="button button-quiet"
                  onClick={() => loadMessages(selectedId, page - 1)}
                  disabled={messagesLoading || sending || page <= 1}
                >
                  上一页
                </button>
                <span>{page} / {totalPages}</span>
                <button
                  type="button"
                  className="button button-quiet"
                  onClick={() => loadMessages(selectedId, page + 1)}
                  disabled={messagesLoading || sending || page >= totalPages}
                >
                  下一页
                </button>
              </div>
            </div>

            {error && <div className="notice error-notice chat-error" role="alert">{error}</div>}

            <div className="message-list" ref={messageListRef}>
              {messagesLoading ? (
                <div className="empty-state small">历史消息加载中…</div>
              ) : messages.length === 0 && !pendingUser && !streamText ? (
                <div className="empty-state small">暂无历史消息，发送第一条故障描述吧。</div>
              ) : (
                messages.map((message, index) => {
                  const isUser = message.role === 'user';
                  return (
                    <article
                      key={message.id ?? `${page}-${index}`}
                      className={isUser ? 'message-row user' : 'message-row assistant'}
                    >
                      <div className="message-avatar">{isUser ? '我' : 'AI'}</div>
                      <div className="message-body">
                        <div className="message-meta">
                          <strong>{isUser ? '我' : 'AI 助手'}</strong>
                          {formatTime(message.createTime || message.createdAt) && (
                            <time>{formatTime(message.createTime || message.createdAt)}</time>
                          )}
                        </div>
                        <div className="message-bubble">{message.content}</div>
                      </div>
                    </article>
                  );
                })
              )}

              {pendingUser && (
                <article className="message-row user">
                  <div className="message-avatar">我</div>
                  <div className="message-body">
                    <div className="message-meta"><strong>我</strong></div>
                    <div className="message-bubble">{pendingUser.content}</div>
                  </div>
                </article>
              )}

              {(sending || streamText) && (
                <article className="message-row assistant">
                  <div className="message-avatar">AI</div>
                  <div className="message-body">
                    <div className="message-meta"><strong>AI 助手</strong></div>
                    <div className="message-bubble streaming-bubble">
                      {streamText || <span className="typing-text">正在思考…</span>}
                      {sending && streamText && <span className="stream-cursor" />}
                    </div>
                  </div>
                </article>
              )}
            </div>

            <form className="chat-composer" onSubmit={handleSend}>
              <textarea
                value={input}
                onChange={(event) => setInput(event.target.value)}
                onKeyDown={(event) => {
                  if (event.key === 'Enter' && !event.shiftKey) {
                    event.preventDefault();
                    handleSend(event);
                  }
                }}
                placeholder="请描述农机故障，Enter 发送，Shift + Enter 换行"
                rows={3}
                disabled={sending}
              />
              <div className="composer-footer">
                <span>{sending ? 'AI 正在回复，请稍候' : '请勿重复提交，回复完成后可继续提问'}</span>
                <button
                  type="submit"
                  className="button button-primary send-button"
                  disabled={sending || !input.trim()}
                >
                  {sending ? '回复中…' : '发送消息'}
                </button>
              </div>
            </form>
          </>
        )}
      </section>
    </div>
  );
}
