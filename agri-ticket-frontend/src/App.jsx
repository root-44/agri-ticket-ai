import { useEffect, useState } from 'react';
import {
  authApi,
  clearSession,
  getStoredUser,
  getToken,
  saveSession,
  saveUser,
} from './api';
import AuthPage from './components/AuthPage';
import ChatPage from './components/ChatPage';
import TicketPage from './components/TicketPage';

const ROLE_LABELS = {
  1: '农户',
  2: '维修师傅',
  3: '管理员',
};

export default function App() {
  const [session, setSession] = useState(() => {
    const token = getToken();
    return token ? { token, user: getStoredUser() } : null;
  });
  const [activePage, setActivePage] = useState('chat');
  const [authNotice, setAuthNotice] = useState('');
  const [globalError, setGlobalError] = useState('');
  const token = session?.token;

  useEffect(() => {
    const onUnauthorized = () => {
      setSession(null);
      setActivePage('chat');
      setAuthNotice('登录状态已失效，请重新登录');
    };
    window.addEventListener('auth:unauthorized', onUnauthorized);
    return () => window.removeEventListener('auth:unauthorized', onUnauthorized);
  }, []);

  useEffect(() => {
    if (!token) return undefined;
    let cancelled = false;

    authApi
      .me()
      .then((user) => {
        if (cancelled || !user) return;
        saveUser(user);
        setSession((current) =>
          current?.token === token ? { ...current, user } : current,
        );
      })
      .catch((error) => {
        if (!cancelled && error.status !== 401) {
          setGlobalError(error.message || '获取用户信息失败');
        }
      });

    return () => {
      cancelled = true;
    };
  }, [token]);

  const handleAuthenticated = ({ token: newToken, user }) => {
    saveSession(newToken, user);
    setSession({ token: newToken, user });
    setActivePage('chat');
    setAuthNotice('');
    setGlobalError('');
  };

  const handleLogout = () => {
    clearSession();
    setSession(null);
    setActivePage('chat');
    setGlobalError('');
  };

  if (!session) {
    return <AuthPage onAuthenticated={handleAuthenticated} notice={authNotice} />;
  }

  const user = session.user;

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark">农</span>
          <div>
            <strong>农机报修平台</strong>
            <span>智能问答 · 工单协同</span>
          </div>
        </div>

        <nav className="main-nav" aria-label="主要功能">
          <button
            type="button"
            className={activePage === 'chat' ? 'nav-button active' : 'nav-button'}
            onClick={() => setActivePage('chat')}
          >
            AI 报修
          </button>
          <button
            type="button"
            className={activePage === 'tickets' ? 'nav-button active' : 'nav-button'}
            onClick={() => setActivePage('tickets')}
          >
            我的工单
          </button>
        </nav>

        <div className="user-area">
          <div className="user-summary">
            <strong>{user?.realName || user?.username || '当前用户'}</strong>
            <span>{ROLE_LABELS[user?.role] || '用户'}</span>
          </div>
          <button type="button" className="button button-quiet" onClick={handleLogout}>
            退出登录
          </button>
        </div>
      </header>

      {globalError && (
        <div className="global-error" role="alert">
          <span>{globalError}</span>
          <button type="button" onClick={() => setGlobalError('')} aria-label="关闭提示">
            ×
          </button>
        </div>
      )}

      <main className="main-content">
        {activePage === 'chat' ? (
          <ChatPage token={session.token} />
        ) : (
          <TicketPage currentUser={user} />
        )}
      </main>
    </div>
  );
}
