import { useCallback, useEffect, useRef, useState } from 'react';
import { ticketApi, userApi } from '../api';

const PAGE_SIZE = 20;
const STATUS_LABELS = {
  0: '草稿',
  1: '已分配',
  2: '处理中',
  3: '已完成',
  4: '已取消',
};
const ROLE_LABELS = {
  1: '农户',
  2: '维修师傅',
  3: '管理员',
};

function statusLabel(status) {
  return STATUS_LABELS[status] ?? `未知状态（${status}）`;
}

function formatTime(value) {
  if (!value) return '—';
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString('zh-CN');
}

function eventTitle(event) {
  const hasFrom = event.fromStatus !== undefined && event.fromStatus !== null;
  const hasTo = event.toStatus !== undefined && event.toStatus !== null;
  if (hasTo && hasFrom) {
    return `${statusLabel(event.fromStatus)} → ${statusLabel(event.toStatus)}`;
  }
  if (hasTo) return `状态更新为：${statusLabel(event.toStatus)}`;
  return event.eventName || event.eventType || '工单记录';
}

export default function TicketPage({ currentUser }) {
  const [tickets, setTickets] = useState([]);
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(1);
  const [total, setTotal] = useState(0);
  const [listLoading, setListLoading] = useState(true);
  const [listError, setListError] = useState('');

  const [selectedId, setSelectedId] = useState(null);
  const [detail, setDetail] = useState(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');

  const [technicians, setTechnicians] = useState([]);
  const [techniciansLoading, setTechniciansLoading] = useState(true);
  const [technicianError, setTechnicianError] = useState('');
  const [assigneeId, setAssigneeId] = useState('');
  const [remark, setRemark] = useState('');
  const [actionPending, setActionPending] = useState('');

  const mountedRef = useRef(true);
  const listRequestRef = useRef(0);
  const detailRequestRef = useRef(0);
  const actionLockRef = useRef(false);

  useEffect(() => {
    mountedRef.current = true;
    return () => {
      mountedRef.current = false;
      listRequestRef.current += 1;
      detailRequestRef.current += 1;
      actionLockRef.current = false;
    };
  }, []);

  const loadTickets = useCallback(async () => {
    const requestId = ++listRequestRef.current;
    setListLoading(true);
    setListError('');
    try {
      const data = await ticketApi.list({ status, page, size: PAGE_SIZE });
      if (!mountedRef.current || requestId !== listRequestRef.current) return;
      setTickets(Array.isArray(data?.records) ? data.records : []);
      setTotal(Number(data?.total) || 0);
    } catch (requestError) {
      if (mountedRef.current && requestId === listRequestRef.current) {
        setListError(requestError.message || '工单列表加载失败');
      }
    } finally {
      if (mountedRef.current && requestId === listRequestRef.current) {
        setListLoading(false);
      }
    }
  }, [status, page]);

  useEffect(() => {
    loadTickets();
  }, [loadTickets]);

  const loadTechnicians = useCallback(async () => {
    setTechniciansLoading(true);
    setTechnicianError('');
    try {
      const data = await userApi.technicians();
      if (!mountedRef.current) return;
      setTechnicians(Array.isArray(data) ? data : []);
    } catch (requestError) {
      if (mountedRef.current) {
        setTechnicianError(requestError.message || '维修师傅列表加载失败');
      }
    } finally {
      if (mountedRef.current) setTechniciansLoading(false);
    }
  }, []);

  useEffect(() => {
    loadTechnicians();
  }, [loadTechnicians]);

  const loadDetail = useCallback(async (ticketId) => {
    const requestId = ++detailRequestRef.current;
    setDetailLoading(true);
    setDetailError('');
    try {
      const data = await ticketApi.detail(ticketId);
      if (!mountedRef.current || requestId !== detailRequestRef.current) return;
      setDetail(data || { ticket: null, events: [] });
    } catch (requestError) {
      if (mountedRef.current && requestId === detailRequestRef.current) {
        setDetailError(requestError.message || '工单详情加载失败');
      }
    } finally {
      if (mountedRef.current && requestId === detailRequestRef.current) {
        setDetailLoading(false);
      }
    }
  }, []);

  const openDetail = (ticketId) => {
    setSelectedId(ticketId);
    setDetail(null);
    setAssigneeId('');
    setRemark('');
    loadDetail(ticketId);
  };

  const closeDetail = () => {
    if (actionLockRef.current) return;
    detailRequestRef.current += 1;
    setSelectedId(null);
    setDetail(null);
    setDetailError('');
  };

  const executeAction = async (key, ticketId, action) => {
    if (actionLockRef.current) return;
    actionLockRef.current = true;
    setActionPending(key);
    setDetailError('');

    try {
      await action();
      if (!mountedRef.current) return;
      setRemark('');
      setAssigneeId('');
      // 状态操作成功后同时刷新列表和 ticket_event 时间线。
      await Promise.all([loadTickets(), loadDetail(ticketId)]);
    } catch (requestError) {
      if (mountedRef.current) {
        setDetailError(requestError.message || '工单操作失败');
      }
    } finally {
      actionLockRef.current = false;
      if (mountedRef.current) setActionPending('');
    }
  };

  const handleConfirm = (ticket) => {
    const technician = technicians.find((item) => String(item.id) === assigneeId);
    if (!technician) {
      setDetailError('请选择要分配的维修师傅');
      return;
    }
    executeAction('confirm', ticket.id, () => ticketApi.confirm(ticket.id, technician.id));
  };

  const handleTransition = (ticket, toStatus) => {
    if (toStatus === 4 && !window.confirm('确定要取消该工单吗？')) return;
    executeAction(`transition-${toStatus}`, ticket.id, () =>
      ticketApi.transition(ticket.id, toStatus, remark.trim()),
    );
  };

  const totalPages = Math.max(1, Math.ceil(total / PAGE_SIZE));
  const ticket = detail?.ticket;
  const events = Array.isArray(detail?.events) ? detail.events : [];
  const ticketStatus = ticket ? Number(ticket.status) : null;
  const hasTransitionActions = [0, 1, 2].includes(ticketStatus);
  const assigneeName = (target) => {
    const technician = technicians.find((item) => String(item.id) === String(target?.assigneeId));
    return technician?.realName || technician?.username
      || (target?.assigneeId ? `师傅 #${target.assigneeId}` : '—');
  };

  return (
    <div className="ticket-page">
      <header className="page-heading">
        <div>
          <span className="section-kicker">WORK ORDERS</span>
          <h1>我的工单</h1>
          <p>查看报修进展，完成分配、处理与取消操作。</p>
        </div>
        <span className="role-badge">{ROLE_LABELS[currentUser?.role] || '当前用户'}</span>
      </header>

      <div className={selectedId ? 'ticket-layout with-detail' : 'ticket-layout'}>
        <section className="ticket-list-panel">
          <div className="ticket-toolbar">
            <label className="status-filter">
              <span>工单状态</span>
              <select
                value={status}
                onChange={(event) => {
                  setStatus(event.target.value);
                  setPage(1);
                }}
              >
                <option value="">全部状态</option>
                {Object.entries(STATUS_LABELS).map(([value, label]) => (
                  <option key={value} value={value}>{label}</option>
                ))}
              </select>
            </label>
            <button
              type="button"
              className="button button-quiet"
              onClick={loadTickets}
              disabled={listLoading}
            >
              {listLoading ? '刷新中…' : '刷新列表'}
            </button>
          </div>

          {listError && (
            <div className="notice error-notice" role="alert">
              <span>{listError}</span>
              <button type="button" onClick={loadTickets}>重试</button>
            </div>
          )}

          <div className="ticket-table-wrap">
            {listLoading ? (
              <div className="empty-state">工单加载中…</div>
            ) : tickets.length === 0 ? (
              <div className="empty-state">当前筛选条件下暂无工单。</div>
            ) : (
              <table className="ticket-table">
                <thead>
                  <tr>
                    <th>工单</th>
                    <th>故障描述</th>
                    <th>状态</th>
                    <th>维修师傅</th>
                    <th>创建时间</th>
                    <th>操作</th>
                  </tr>
                </thead>
                <tbody>
                  {tickets.map((item) => (
                    <tr
                      key={item.id}
                      className={String(item.id) === String(selectedId) ? 'selected-row' : ''}
                    >
                      <td>
                        <strong>{item.ticketNo || `工单 #${item.id}`}</strong>
                        <small>#{item.id}</small>
                      </td>
                      <td className="description-cell">{item.faultDesc || '—'}</td>
                      <td>
                        <span className={`status-badge status-${item.status}`}>
                          {statusLabel(item.status)}
                        </span>
                      </td>
                      <td>{assigneeName(item)}</td>
                      <td>{formatTime(item.createTime || item.createdAt)}</td>
                      <td>
                        <button
                          type="button"
                          className="button button-link"
                          onClick={() => openDetail(item.id)}
                        >
                          查看详情
                        </button>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>

          <div className="list-footer">
            <span>共 {total} 条工单</span>
            <div className="pagination">
              <button
                type="button"
                className="button button-quiet"
                onClick={() => setPage((current) => Math.max(1, current - 1))}
                disabled={listLoading || page <= 1}
              >
                上一页
              </button>
              <span>第 {page} / {totalPages} 页</span>
              <button
                type="button"
                className="button button-quiet"
                onClick={() => setPage((current) => Math.min(totalPages, current + 1))}
                disabled={listLoading || page >= totalPages}
              >
                下一页
              </button>
            </div>
          </div>
        </section>

        {selectedId && (
          <aside className="ticket-detail-panel">
            <div className="detail-heading">
              <div>
                <span className="section-kicker">TICKET DETAIL</span>
                <h2>工单 #{selectedId}</h2>
              </div>
              <button
                type="button"
                className="icon-button"
                onClick={closeDetail}
                disabled={Boolean(actionPending)}
                aria-label="关闭详情"
              >
                ×
              </button>
            </div>

            {detailError && <div className="notice error-notice" role="alert">{detailError}</div>}

            {detailLoading ? (
              <div className="empty-state">详情加载中…</div>
            ) : !ticket ? (
              <div className="empty-state small">未获取到工单详情。</div>
            ) : (
              <>
                <div className="detail-summary">
                  <div className="detail-title-row">
                    <h3>{ticket.ticketNo || `工单 #${ticket.id}`}</h3>
                    <span className={`status-badge status-${ticket.status}`}>
                      {statusLabel(ticket.status)}
                    </span>
                  </div>
                  <p className="ticket-description">{ticket.faultDesc || '暂无故障描述'}</p>
                  <dl className="detail-grid">
                    <div><dt>维修师傅</dt><dd>{ticket.assigneeId ? assigneeName(ticket) : '待分配'}</dd></div>
                    <div><dt>报修地址</dt><dd>{ticket.address || '—'}</dd></div>
                    <div><dt>创建时间</dt><dd>{formatTime(ticket.createTime || ticket.createdAt)}</dd></div>
                    <div><dt>更新时间</dt><dd>{formatTime(ticket.updateTime || ticket.updatedAt)}</dd></div>
                  </dl>
                </div>

                {(ticketStatus === 0 || hasTransitionActions) && (
                  <section className="ticket-actions">
                    <h3>工单操作</h3>
                    <p className="action-hint">操作按钮按状态展示，实际权限由后端校验。</p>

                    {ticketStatus === 0 && (
                      <div className="assignee-form">
                        <label className="field">
                          <span>选择维修师傅</span>
                          <select
                            value={assigneeId}
                            onChange={(event) => setAssigneeId(event.target.value)}
                            disabled={techniciansLoading || Boolean(actionPending)}
                          >
                            <option value="">
                              {techniciansLoading ? '师傅列表加载中…' : '请选择维修师傅'}
                            </option>
                            {technicians.map((technician) => (
                              <option key={technician.id} value={String(technician.id)}>
                                {technician.realName || technician.username || `师傅 #${technician.id}`}
                                {technician.phone ? `（${technician.phone}）` : ''}
                              </option>
                            ))}
                          </select>
                        </label>
                        {technicianError && (
                          <div className="inline-error">
                            <span>{technicianError}</span>
                            <button type="button" onClick={loadTechnicians}>重试</button>
                          </div>
                        )}
                        <button
                          type="button"
                          className="button button-primary"
                          onClick={() => handleConfirm(ticket)}
                          disabled={!assigneeId || Boolean(actionPending)}
                        >
                          {actionPending === 'confirm' ? '分配中…' : '确认分配'}
                        </button>
                      </div>
                    )}

                    {hasTransitionActions && (
                      <label className="field remark-field">
                        <span>处理备注（可选）</span>
                        <textarea
                          rows={2}
                          value={remark}
                          onChange={(event) => setRemark(event.target.value)}
                          placeholder="填写开始处理、完成或取消的备注"
                          disabled={Boolean(actionPending)}
                        />
                      </label>
                    )}

                    {/* 0/1/2 可取消；1 开始处理；2 完成，其他状态不展示流转按钮。 */}
                    <div className="action-buttons">
                      {ticketStatus === 1 && (
                        <button
                          type="button"
                          className="button button-primary"
                          onClick={() => handleTransition(ticket, 2)}
                          disabled={Boolean(actionPending)}
                        >
                          {actionPending === 'transition-2' ? '提交中…' : '开始处理'}
                        </button>
                      )}
                      {ticketStatus === 2 && (
                        <button
                          type="button"
                          className="button button-primary"
                          onClick={() => handleTransition(ticket, 3)}
                          disabled={Boolean(actionPending)}
                        >
                          {actionPending === 'transition-3' ? '提交中…' : '完成工单'}
                        </button>
                      )}
                      {hasTransitionActions && (
                        <button
                          type="button"
                          className="button button-danger"
                          onClick={() => handleTransition(ticket, 4)}
                          disabled={Boolean(actionPending)}
                        >
                          {actionPending === 'transition-4' ? '取消中…' : '取消工单'}
                        </button>
                      )}
                    </div>
                  </section>
                )}

                <section className="timeline-section">
                  <h3>处理时间线</h3>
                  {events.length === 0 ? (
                    <div className="empty-state small">暂无工单事件。</div>
                  ) : (
                    <ol className="timeline">
                      {events.map((event, index) => (
                        <li key={event.id ?? `${event.createTime || event.createdAt}-${index}`}>
                          <span className="timeline-dot" />
                          <div className="timeline-content">
                            <strong>{eventTitle(event)}</strong>
                            <time>{formatTime(event.createTime || event.createdAt)}</time>
                            {event.remark && <p>{event.remark}</p>}
                            {(event.operatorName || event.operatorRealName) && (
                              <small>操作人：{event.operatorName || event.operatorRealName}</small>
                            )}
                          </div>
                        </li>
                      ))}
                    </ol>
                  )}
                </section>
              </>
            )}
          </aside>
        )}
      </div>
    </div>
  );
}
