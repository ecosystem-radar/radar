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

  const params = new URLSearchParams(window.location.search);
  const planPath = params.get('plan') || '';
  const draftId = params.get('draft') || '';
  const textarea = document.getElementById('planEditor');
  const nameEl = document.getElementById('planName');
  const pathEl = document.getElementById('planPath');
  const statusEl = document.getElementById('saveStatus');
  const saveBtn = document.getElementById('saveBtn');
  const errorEl = document.getElementById('editorError');

  function configureBack() {
    const project = params.get('project') || '';
    const draft = params.get('draft') || '';
    const href = project
      ? `/project.html?project=${encodeURIComponent(project)}${draft ? `&draft=${encodeURIComponent(draft)}` : ''}#draft`
      : '/projects.html';
    const back = document.querySelector('.editor-back');
    if (back) {
      back.href = href;
      const label = back.querySelector('span');
      if (label) label.textContent = 'Back';
    }
    const crumb = document.querySelector('.crumbs a');
    if (crumb) {
      crumb.href = href;
      crumb.textContent = project || 'Projects';
    }
  }

  let editor = null;
  let loaded = false;
  let dirty = false;
  let autoHintTimer = null;
  let lastTabAt = 0;
  let pendingTab = null;

  const HINTS = ['name: ', 'displayName: ', 'description: ', 'features:', '  feature: ', '  ecosystem: '];

  const setStatus = (text, tone = '') => {
    statusEl.textContent = text;
    statusEl.className = `editor-status ${tone}`;
  };
  const showError = (message) => {
    errorEl.hidden = false;
    errorEl.textContent = message;
  };
  const clearError = () => {
    errorEl.hidden = true;
    errorEl.textContent = '';
  };
  const refreshEditor = () => { if (editor) editor.refresh(); };

  function mountResources(projectId) {
    window.RadarResourcePanel?.mountTests(
      document.getElementById('resourcePanel'), projectId || 'radar-project', !draftId);
  }

  function planHint(cm) {
    const cursor = cm.getCursor();
    const before = cm.getLine(cursor.line).slice(0, cursor.ch);
    const token = cm.getTokenAt(cursor);
    const typed = token.string.slice(0, cursor.ch - token.start);
    const list = HINTS.filter((hint) => !typed.trim() || hint.trim().toLowerCase().startsWith(typed.trim().toLowerCase()));
    return {
      list: list.map((hint) => ({ text: hint, displayText: hint })),
      from: CodeMirror.Pos(cursor.line, cursor.ch - typed.length),
      to: CodeMirror.Pos(cursor.line, cursor.ch),
    };
  }

  function cancelPendingTab() {
    if (pendingTab) {
      window.clearTimeout(pendingTab);
      pendingTab = null;
    }
  }

  function handleTab(cm) {
    if (cm.state.completionActive) {
      cm.state.completionActive.pick();
      return;
    }
    const now = Date.now();
    const doubleTab = now - lastTabAt < 360;
    lastTabAt = now;
    if (doubleTab) {
      cancelPendingTab();
      cm.showHint({ hint: planHint, completeSingle: false });
      return;
    }
    pendingTab = window.setTimeout(() => {
      pendingTab = null;
      cm.execCommand('indentMore');
    }, 260);
  }

  function initEditor() {
    if (typeof CodeMirror === 'undefined') {
      textarea.hidden = false;
      textarea.readOnly = !draftId;
      setStatus(draftId ? 'plain editor' : 'read-only · open a draft to edit');
      window.RadarActiveEditor = {
        getValue: () => textarea.value,
        setValue: (value) => { textarea.value = value; },
      };
      return;
    }
    CodeMirror.registerHelper('hint', 'yaml', planHint);
    editor = CodeMirror.fromTextArea(textarea, {
      mode: 'yaml',
      readOnly: !draftId,
      theme: 'material-darker',
      lineNumbers: true,
      lineWrapping: true,
      indentUnit: 2,
      tabSize: 2,
      autoCloseBrackets: true,
      styleActiveLine: true,
      extraKeys: {
        Tab: handleTab,
        'Shift-Tab': 'indentLess',
        'Ctrl-Space': 'autocomplete',
      },
      hintOptions: { completeSingle: false },
    });
    editor.on('change', () => {
      if (!loaded) return;
      dirty = true;
      setStatus('unsaved changes', 'is-dirty');
    });
    editor.on('inputRead', (cm, change) => {
      if (!loaded || change.origin !== '+input' || !change.text.join('').trim()) return;
      window.clearTimeout(autoHintTimer);
      autoHintTimer = window.setTimeout(() => {
        if (cm.state.completionActive) return;
        const hint = planHint(cm);
        if (hint.list.length) cm.showHint({ hint: planHint, completeSingle: false });
      }, 90);
    });
    editor.on('focus', refreshEditor);
    editor.setSize(null, 'min(62vh, 680px)');
    refreshEditor();
    window.addEventListener('resize', refreshEditor);
    if (document.fonts?.ready) document.fonts.ready.then(refreshEditor);
    [100, 350, 1000, 2000].forEach((delay) => window.setTimeout(refreshEditor, delay));
    window.RadarActiveEditor = {
      getValue: () => editor ? editor.getValue() : textarea.value,
      setValue: (value) => { if (editor) editor.setValue(value); else textarea.value = value; },
    };
  }

  async function load() {
    if (!planPath) {
      showError('No plan selected. Open this page from a plan.');
      setStatus('missing plan');
      return;
    }
    pathEl.textContent = planPath;
    document.title = `Radar · ${planPath.split('/').pop()}`;
    try {
      const response = await fetch(`/tests-api/api/feature/plan/source?plan=${encodeURIComponent(planPath)}`, { cache: 'no-store' });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      const data = body ? JSON.parse(body) : {};
      const content = data.content || '';
      const display = content.match(/^\s*displayName:\s*(.+)$/m);
      const name = content.match(/^\s*name:\s*(.+)$/m);
      nameEl.textContent = (display ? display[1] : name ? name[1] : planPath).replace(/^['"]|['"]$/g, '');
      if (editor) editor.setValue(content); else textarea.value = content;
      refreshEditor();
      loaded = true;
      dirty = false;
      setStatus(draftId ? 'saved' : 'read-only · open a draft to edit');
      saveBtn.disabled = !draftId;
      saveBtn.title = draftId ? '' : 'Open a draft first to save changes';
      if (saveBtn.parentElement?.classList.contains('editor-save-wrap')) saveBtn.parentElement.title = saveBtn.title;
      clearError();
      mountResources(data.projectId);
    } catch (error) {
      showError(`Could not load plan: ${error.message}`);
      setStatus('load failed');
    }
  }

  async function save() {
    if (!loaded || !editor) return;
    if (!draftId) {
      setStatus('read-only · open a draft to edit');
      return;
    }
    clearError();
    saveBtn.disabled = true;
    setStatus('saving…');
    try {
      const response = await fetch('/tests-api/api/feature/plan/source', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ plan: planPath, content: editor.getValue() }),
      });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      dirty = false;
      setStatus(`saved ${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`, 'is-saved');
    } catch (error) {
      showError(`Could not save plan: ${error.message}`);
      setStatus('save failed');
    } finally {
      saveBtn.disabled = false;
    }
  }

  saveBtn.addEventListener('click', save);
  configureBack();
  initEditor();
  load();
})();
