/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

(() => {
  'use strict';

  const state = { sessionId: null, sessionName: null, ecosystem: null, token: null, baseUrl: null,
    providerType: 'openai', model: null, temperature: 0, liveSessionId: null, busy: false, projectId: 'radar-project', liveSource: null };
  const $ = (id) => document.getElementById(id);

  const welcomeMarkup = () => `
    <div class="chat-welcome" id="chatWelcome">
      <div class="welcome-icon"><svg class="icon"><use href="#i-spark"/></svg></div>
      <h2>What should we build?</h2>
      <p>Describe the ecosystem, or ask for a change to the current one.</p>
      <div class="suggestions">
        <button type="button" class="suggestion">Create an ecosystem with Postgres and a REST API</button>
        <button type="button" class="suggestion">Add a Kafka unit to this ecosystem</button>
        <button type="button" class="suggestion">Add an HTTP endpoint check</button>
      </div>
    </div>`;

  function toast(message, kind = '') {
    const el = $('toast');
    if (!el) return;
    el.textContent = message;
    el.className = `toast show ${kind}`;
    clearTimeout(toast.timer);
    toast.timer = setTimeout(() => { el.className = 'toast'; }, 3000);
  }

  function scrollToBottom() {
    const el = $('chatLog');
    if (el) el.scrollTop = el.scrollHeight;
  }

  function setApiState(mode) {
    const dot = $('chatApiDot');
    const status = $('chatApiStatus');
    const pill = $('chatStatePill');
    if (dot) dot.className = `runner-dot ${mode === 'error' ? 'offline' : 'online'}`;
    if (status) status.textContent = mode === 'thinking' ? 'Thinking…' : mode === 'error' ? 'Unavailable' : 'Ready';
    if (pill) {
      pill.className = `status-pill ${mode === 'thinking' ? 'warn' : mode === 'error' ? 'error' : 'ok'}`;
      pill.textContent = mode === 'thinking' ? 'THINKING' : mode === 'error' ? 'OFFLINE' : 'ONLINE';
    }
  }

  function updateSession() {
    const footer = $('sessionName');
    if (!footer) return;
    const name = state.sessionName || state.sessionId || '';
    footer.textContent = name || 'new session';
    footer.title = name ? `Session ${name}` : 'A session is created with the first message';
  }

  function openTokenDialog(message = '', locked = false) {
    const dialog = $('tokenDialog');
    if (!dialog) return;
    const error = $('tokenError');
    if (error) {
      error.hidden = !message;
      error.textContent = message || '';
    }
    const input = $('tokenInput');
    const fields = ['tokenBaseUrlInput', 'tokenModelInput', 'tokenTemperatureInput'];
    const submit = $('tokenSubmit');
    if (input) input.disabled = locked;
    fields.forEach((id) => { const el = $(id); if (el) el.disabled = locked; });
    if (submit) submit.disabled = locked;
    if (typeof dialog.showModal === 'function') {
      if (!dialog.open) dialog.showModal();
    } else {
      dialog.setAttribute('open', '');
    }
    if (!locked) input?.focus();
  }

  async function loadToken() {
    try {
      const response = await fetch('/api/openapi-token', { cache: 'no-store' });
      if (response.status === 401) {
        openTokenDialog('Sign in to configure your AI token.', true);
        return;
      }
      if (!response.ok || response.status === 204) {
        openTokenDialog();
        return;
      }
      const body = await response.json().catch(() => ({}));
      if (!body?.token || !body?.baseUrl || !body?.model) {
        openTokenDialog();
        return;
      }
      state.token = body.token;
      state.baseUrl = body.baseUrl || '';
      state.model = body.model || '';
      state.providerType = body.providerType || 'openai';
      state.temperature = Number(body.temperature ?? 0);
    } catch (error) {
      openTokenDialog('Could not load your AI token.');
    }
  }

  async function saveToken(event) {
    event.preventDefault();
    const input = $('tokenInput');
    const token = (input?.value || '').trim();
    const baseUrl = ($('tokenBaseUrlInput')?.value || '').trim();
    const model = ($('tokenModelInput')?.value || '').trim();
    const temperature = Number($('tokenTemperatureInput')?.value || 0);
    const error = $('tokenError');
    if (!baseUrl) {
      if (error) { error.hidden = false; error.textContent = 'Enter the provider URL first.'; }
      return;
    }
    if (!model) {
      if (error) { error.hidden = false; error.textContent = 'Enter the model name.'; }
      return;
    }
    if (!token) {
      if (error) { error.hidden = false; error.textContent = 'Enter a token first.'; }
      return;
    }
    const submit = $('tokenSubmit');
    if (submit) submit.disabled = true;
    try {
      const response = await fetch('/api/openapi-token', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, baseUrl, model, temperature, providerType: 'openai' }),
      });
      if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
      state.token = token;
      state.baseUrl = baseUrl;
      state.model = model;
      state.temperature = temperature;
      state.providerType = 'openai';
      $('tokenDialog')?.close();
      toast('AI token saved.', 'ok');
    } catch (err) {
      if (error) { error.hidden = false; error.textContent = err.message || 'Could not save the token.'; }
    } finally {
      if (submit) submit.disabled = false;
    }
  }

  function markRestoredSession() {
    const note = $('chatWelcome')?.querySelector('p');
    if (note) note.textContent = 'Continuing your last chat session. Ask a follow-up or start a new chat.';
  }

  function persistSession(sessionId, ecosystem = '') {
    if (!sessionId) return Promise.resolve();
    const suffix = ecosystem ? `&ecosystem=${encodeURIComponent(ecosystem)}` : '';
    return fetch(`/api/chat/session?sessionId=${encodeURIComponent(sessionId)}${suffix}`, { method: 'POST' }).catch(() => {});
  }

  let persistQueue = Promise.resolve();

  function persistMessage(sessionId, role, text) {
    if (!sessionId || !text) return persistQueue;
    // Serialize transcript writes: SSE comments arrive in bursts and parallel
    // POSTs would otherwise land in the wrong order.
    persistQueue = persistQueue
      .then(() => fetch('/api/chat/message', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ sessionId, role, text }),
      }))
      .catch(() => {});
    return persistQueue;
  }

  function renderTranscript(messages) {
    const list = Array.isArray(messages) ? messages : [];
    if (!list.length) return false;
    list.forEach((message) => {
      const role = message?.role || '';
      const text = message?.text || '';
      if (!text) return;
      if (role === 'user') {
        addMessage('user', text);
      } else if (role === 'assistant') {
        addMessage('assistant', text);
      } else {
        const card = reportFromText(text);
        addAgentMessage(role || 'Agent', text, false, card ? reportCard(card).html : null);
      }
    });
    return true;
  }

  async function loadSession() {
    try {
      const response = await fetch('/api/chat/session', { cache: 'no-store' });
      if (!response.ok || response.status === 204) return;
      const body = await response.json().catch(() => ({}));
      if (!body?.sessionId || state.sessionId) return;
      state.sessionId = body.sessionId;
      state.sessionName = body.name || body.sessionId;
      state.ecosystem = body.ecosystem || null;
      updateSession();
      if (!renderTranscript(body.messages)) markRestoredSession();
    } catch (error) {
      // The console still works when no session is stored for the user.
    }
  }

  function addMessage(role, text) {
    const log = $('chatLog');
    if (!log) return null;
    $('chatWelcome')?.remove();
    const user = role === 'user';
    const row = document.createElement('div');
    row.className = `chat-msg ${user ? 'user' : 'assistant'}`;
    row.innerHTML = `
      <span class="msg-avatar"><svg class="icon"><use href="#${user ? 'i-chat' : 'i-spark'}"/></svg></span>
      <div class="msg-body">
        <div class="msg-meta"><span>${user ? 'YOU' : 'RADAR'}</span><span>·</span><span>${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}</span></div>
        <div class="msg-bubble"></div>
      </div>`;
    row.querySelector('.msg-bubble').textContent = text || '';
    log.append(row);
    scrollToBottom();
    return row.querySelector('.msg-bubble');
  }

  function addAgentMessage(agent, text, persist = true, html = null) {
    const log = $('chatLog');
    if (!log) return;
    $('chatWelcome')?.remove();
    const key = String(agent || 'Agent').toLowerCase();
    const row = document.createElement('div');
    row.className = `chat-msg assistant agent-message agent-${key}`;
    row.innerHTML = `
      <span class="msg-avatar"><svg class="icon"><use href="#i-spark"/></svg></span>
      <div class="msg-body">
        <div class="msg-meta"><span class="agent-name">${escapeHtml(agent || 'Agent')}</span><span>·</span><span>live</span></div>
        <div class="msg-bubble"></div>
      </div>`;
    const bubble = row.querySelector('.msg-bubble');
    if (html) bubble.innerHTML = html; else bubble.textContent = text || '';
    log.append(row);
    scrollToBottom();
    if (persist) persistMessage(state.sessionId, agent || 'Agent', text);
    return row;
  }

  function reportCard({ ecosystem, projectId, filePath, ground, components, checks }) {
    const link = ecosystem
      ? `<a class="report-link" href="/ecosystem-edit.html?ecosystem=${encodeURIComponent(ecosystem)}">${escapeHtml(ecosystem)}</a>`
      : 'unknown';
    const rows = [
      ['Ecosystem', link],
      ['Project', escapeHtml(projectId || 'unknown')],
      ['File', `<code>${escapeHtml(filePath || '—')}</code>`],
      ['Ground', escapeHtml(ground || 'unknown')],
      ['Components', escapeHtml(components || 'none')],
      ['Checks', escapeHtml(checks || 'none')],
    ];
    const html = `${rows
      .map(([label, value]) => `<div class="report-line"><span>${escapeHtml(label)}</span><div>${value}</div></div>`)
      .join('')}<div class="report-done">Work is done.</div>`;
    const text = [
      `Ecosystem: ${ecosystem || 'unknown'}`,
      `Project: ${projectId || 'unknown'}`,
      `File: ${filePath || '—'}`,
      `Ground: ${ground || 'unknown'}`,
      `Components: ${components || 'none'}`,
      `Checks: ${checks || 'none'}`,
      'Work is done.',
    ].join('\n');
    return { html, text };
  }

  function reportFromText(text) {
    const field = (name) => {
      const match = new RegExp(`^${name}:\\s*(.+)$`, 'm').exec(text || '');
      return match ? match[1].trim() : '';
    };
    const ecosystem = field('Ecosystem');
    const filePath = field('File');
    if (!ecosystem || !filePath || filePath === '—') return null;
    return {
      ecosystem,
      projectId: field('Project'),
      filePath,
      ground: field('Ground'),
      components: field('Components'),
      checks: field('Checks'),
    };
  }

  function addAgentReport(report) {
    const ecosystem = report?.ecosystem || '';
    if (ecosystem) {
      state.ecosystem = ecosystem;
      updateSession();
      persistSession(state.sessionId, state.ecosystem);
    }
    const projectId = report?.source?.projectId || state.projectId || 'radar-project';
    const filePath = ecosystem
      ? `projects/${projectId}/ecosystems/${ecosystem}/${ecosystem}.json`
      : '—';
    const checks = Array.isArray(report?.checks) ? report.checks : [];
    const components = Array.isArray(report?.status?.components) ? report.status.components : [];
    const card = reportCard({
      ecosystem,
      projectId,
      filePath,
      ground: report?.status?.overall || 'unknown',
      components: components.map((item) => `${item.name} (${item.status})`).join(', '),
      checks: checks.map((item) => `${item.url} -> ${item.status}`).join(', '),
    });
    addAgentMessage('Engineer', card.text, true, card.html);
  }

  function startEcosystemSession(text) {
    if (state.busy) return;
    const textarea = $('chatText');
    const send = $('sendBtn');
    state.busy = true;
    setApiState('thinking');
    if (send) send.disabled = true;
    if (textarea) {
      textarea.value = '';
      textarea.style.height = 'auto';
      textarea.focus();
    }
    addMessage('user', text);

    fetch('/agent-api/sessions', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
      body: JSON.stringify({
        request: text,
        projectId: state.projectId,
        ecosystem: state.ecosystem || '',
        threadId: state.sessionId || '',
        provider: {
          type: state.providerType || 'openai',
          base_url: state.baseUrl,
          api_key: state.token,
          model: state.model,
          temperature: state.temperature || 0,
        },
      }),
    })
      .then(async (response) => {
        const body = await response.json().catch(() => ({}));
        if (!response.ok) throw new Error(body.error || body.message || `HTTP ${response.status}`);
        if (!body.sessionId) throw new Error('Agent server did not return a session id');
        // The agent server generates a run id per message; the chat session id is
        // kept stable so a returned conversation keeps appending to one transcript.
        if (!state.sessionId) {
          state.sessionId = body.sessionId;
          state.sessionName = body.sessionId;
        }
        state.liveSessionId = body.sessionId;
        updateSession();
        // Store the user turn before consuming the stream so the transcript order
        // is user -> agent comments, not a race between two requests.
        const persisted = persistSession(state.sessionId)
          .then(() => persistMessage(state.sessionId, 'user', text));
        return { liveSessionId: body.sessionId, persisted };
      })
      .then(async ({ liveSessionId, persisted }) => {
        await persisted;
        const source = new EventSource(`/agent-api/sessions/${encodeURIComponent(liveSessionId)}/events`);
        state.liveSource = source;
        let finished = false;
        const finish = () => {
          if (finished) return;
          finished = true;
          source.close();
          state.liveSource = null;
          state.liveSessionId = null;
          state.busy = false;
          if (send) send.disabled = false;
          setApiState('ready');
        };
        source.onmessage = (event) => {
          let data;
          try { data = JSON.parse(event.data); } catch { return; }
          if (data.type === 'comment') addAgentMessage(data.agent, data.message);
          else if (data.type === 'done') { addAgentReport(data.report); finish(); }
          else if (data.type === 'error') { addAgentMessage(data.agent || 'Engineer', data.message); finish(); }
        };
        source.onerror = () => {
          if (!finished) {
            addAgentMessage('Engineer', 'The live session connection was interrupted.');
            finish();
          }
        };
      })
      .catch((error) => {
        addMessage('assistant', `Could not start the live session: ${error.message || 'request failed'}`);
        state.busy = false;
        if (send) send.disabled = false;
        setApiState('error');
        setTimeout(() => setApiState('ready'), 3500);
      });
  }

  function sendMessage(raw) {
    const text = (raw || '').trim();
    if (!text || state.busy) return;
    if (!state.token || !state.baseUrl || !state.model) {
      openTokenDialog('Enter your provider URL, model and token to start chatting.');
      return;
    }
    startEcosystemSession(text);
  }

  function resetChat() {
    if (state.busy) {
      toast('Wait for the current answer to finish.', 'error');
      return;
    }
    state.liveSource?.close();
    state.liveSource = null;
    state.liveSessionId = null;
    state.sessionId = null;
    state.sessionName = null;
    state.ecosystem = null;
    updateSession();
    fetch('/api/chat/session', { method: 'DELETE' }).catch(() => {});
    const log = $('chatLog');
    if (log) log.innerHTML = welcomeMarkup();
    const textarea = $('chatText');
    if (textarea) {
      textarea.value = '';
      textarea.style.height = 'auto';
      textarea.focus();
    }
    setApiState('ready');
    toast('New chat ready.', 'ok');
  }

  async function loadSettings() {
    const select = $('chatProject');
    if (!select) return;
    let projects = [];
    let defaultProject = 'radar-project';
    try {
      const [projectResponse, auth] = await Promise.all([
        fetch('/api/projects', { cache: 'no-store' }),
        fetch('/api/auth/status', { cache: 'no-store' }).then((response) => response.json()).catch(() => ({})),
      ]);
      if (projectResponse.ok) projects = await projectResponse.json();
      if (auth?.defaultProject) defaultProject = auth.defaultProject;
    } catch (error) {
      projects = [];
    }
    const names = projects.map((project) => project.projectId || project.name);
    if (!names.includes(defaultProject)) defaultProject = names.includes('radar-project') ? 'radar-project' : (names[0] || 'radar-project');
    state.projectId = defaultProject;
    select.innerHTML = (names.length ? names : ['radar-project']).map((name) =>
      `<option value="${escapeHtml(name)}">${escapeHtml(name)}</option>`).join('');
    select.value = state.projectId;
    select.addEventListener('change', () => { state.projectId = select.value; });
  }

  function escapeHtml(value) {
    return String(value ?? '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');
  }

  function bind() {
    $('chatForm')?.addEventListener('submit', (event) => {
      event.preventDefault();
      sendMessage($('chatText')?.value);
    });
    $('chatText')?.addEventListener('keydown', (event) => {
      if (event.key === 'Enter' && !event.shiftKey) {
        event.preventDefault();
        $('chatForm')?.requestSubmit();
      }
    });
    $('chatText')?.addEventListener('input', (event) => {
      const el = event.target;
      el.style.height = 'auto';
      el.style.height = `${Math.min(el.scrollHeight, 120)}px`;
    });
    $('chatLog')?.addEventListener('click', (event) => {
      const suggestion = event.target.closest('.suggestion');
      if (suggestion) sendMessage(suggestion.textContent);
    });
    $('newChatTop')?.addEventListener('click', resetChat);
    $('newChatSide')?.addEventListener('click', resetChat);
    $('tokenCancel')?.addEventListener('click', () => {
      $('tokenDialog')?.close();
      window.location.href = '/projects.html';
    });
  }

  bind();
  loadSettings();
  updateSession();
  loadToken();
  loadSession();
  setApiState('ready');
  $('chatText')?.focus();
})();
