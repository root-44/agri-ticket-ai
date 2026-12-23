import { useEffect, useState } from 'react';
import { authApi } from '../api';

const EMPTY_FORM = {
  username: '',
  password: '',
  realName: '',
  phone: '',
};

export default function AuthPage({ onAuthenticated, notice }) {
  const [mode, setMode] = useState('login');
  const [form, setForm] = useState(EMPTY_FORM);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  useEffect(() => {
    if (notice) setMessage(notice);
  }, [notice]);

  const updateField = (event) => {
    const { name, value } = event.target;
    setForm((current) => ({ ...current, [name]: value }));
  };

  const switchMode = (nextMode) => {
    setMode(nextMode);
    setError('');
    setMessage('');
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    if (submitting) return;

    setSubmitting(true);
    setError('');
    setMessage('');

    const username = form.username.trim();
    const payload = {
      username,
      password: form.password,
      realName: form.realName.trim(),
      phone: form.phone.trim(),
    };

    try {
      if (mode === 'register') {
        await authApi.register(payload);
        setMode('login');
        setForm((current) => ({ ...EMPTY_FORM, username: current.username }));
        setMessage('注册成功，请使用新账号登录');
      } else {
        const result = await authApi.login({ username, password: form.password });
        if (!result?.token) {
          throw new Error('登录响应中缺少 token');
        }
        onAuthenticated(result);
      }
    } catch (requestError) {
      setError(requestError.message || '操作失败，请稍后重试');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <main className="auth-page">
      <section className="auth-intro">
        <span className="eyebrow">AGRI SERVICE</span>
        <h1>让农机故障，更快得到响应。</h1>
        <p>通过 AI 描述故障并生成报修工单，在线协同维修师傅，跟踪每一次处理进展。</p>
        <div className="intro-points">
          <span>智能故障问答</span>
          <span>维修进度追踪</span>
          <span>工单全程留痕</span>
        </div>
      </section>

      <section className="auth-card" aria-labelledby="auth-title">
        <div className="auth-tabs" role="tablist" aria-label="登录或注册">
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'login'}
            className={mode === 'login' ? 'auth-tab active' : 'auth-tab'}
            onClick={() => switchMode('login')}
          >
            登录
          </button>
          <button
            type="button"
            role="tab"
            aria-selected={mode === 'register'}
            className={mode === 'register' ? 'auth-tab active' : 'auth-tab'}
            onClick={() => switchMode('register')}
          >
            注册
          </button>
        </div>

        <div className="auth-heading">
          <h2 id="auth-title">{mode === 'login' ? '欢迎回来' : '创建账号'}</h2>
          <p>{mode === 'login' ? '登录后继续处理您的农机报修' : '注册农户账号，开始使用报修服务'}</p>
        </div>

        {message && <div className="notice success-notice">{message}</div>}
        {error && <div className="notice error-notice" role="alert">{error}</div>}

        <form className="auth-form" onSubmit={handleSubmit}>
          <label className="field">
            <span>用户名</span>
            <input
              name="username"
              value={form.username}
              onChange={updateField}
              autoComplete="username"
              placeholder="请输入用户名"
              required
              autoFocus
            />
          </label>
          <label className="field">
            <span>密码</span>
            <input
              type="password"
              name="password"
              value={form.password}
              onChange={updateField}
              autoComplete={mode === 'login' ? 'current-password' : 'new-password'}
              placeholder="请输入密码"
              required
            />
          </label>

          {mode === 'register' && (
            <>
              <label className="field">
                <span>真实姓名</span>
                <input
                  name="realName"
                  value={form.realName}
                  onChange={updateField}
                  autoComplete="name"
                  placeholder="请输入真实姓名"
                  required
                />
              </label>
              <label className="field">
                <span>手机号</span>
                <input
                  type="tel"
                  name="phone"
                  value={form.phone}
                  onChange={updateField}
                  autoComplete="tel"
                  placeholder="请输入手机号"
                  required
                />
              </label>
            </>
          )}

          <button type="submit" className="button button-primary auth-submit" disabled={submitting}>
            {submitting
              ? mode === 'login' ? '登录中…' : '注册中…'
              : mode === 'login' ? '登录' : '注册'}
          </button>
        </form>
      </section>
    </main>
  );
}
