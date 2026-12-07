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
  const featurePath = params.get('feature') || '';
  const draftId = params.get('draft') || '';
  const textarea = document.getElementById('featureEditor');
  const nameEl = document.getElementById('featureName');
  const pathEl = document.getElementById('featurePath');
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
  let dirty = false;
  let loaded = false;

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
  const sourceName = (content) => {
    const match = content.match(/^\s*Feature:\s*(.+)$/m);
    return match ? match[1].trim() : featurePath.split('/').pop().replace(/\.rfreature$/, '');
  };

  let stepDefinitions = [];
  let resourcePaths = [];
  let autoHintTimer = null;

  const STEP_WORDS = ['Given', 'When', 'Then', 'And', 'But'];
  const STRUCTURE_HINTS = ['Feature: ', 'Scenario: ', 'Scenario Outline: ', 'Background:', 'Before every feature:', 'Aliases:', 'Given ', 'When ', 'Then ', 'And ', 'But '];

  function refreshEditor() {
    if (editor) editor.refresh();
  }

  function quoteContext(cm) {
    const cursor = cm.getCursor();
    const line = cm.getLine(cursor.line);
    const before = line.slice(0, cursor.ch);
    const after = line.slice(cursor.ch);
    let quote = null;
    let open = -1;
    for (let i = 0; i < before.length; i += 1) {
      const char = before[i];
      if ((char === "'" || char === '"') && before[i - 1] !== '\\') {
        if (quote === char) {
          quote = null;
          open = -1;
        } else if (!quote) {
          quote = char;
          open = i;
        }
      }
    }
    if (!quote) return null;
    const close = after.indexOf(quote);
    const typed = before.slice(open + 1);
    const to = cursor.ch + (close >= 0 ? close : 0);
    return { quote, open, typed, to, line: cursor.line, cursor };
  }

  function featureAliases() {
    if (!editor) return [];
    const lines = editor.getValue().split('\n');
    let inAliases = false;
    const aliases = [];
    for (const line of lines) {
      if (/^\s*Aliases:\s*$/i.test(line)) {
        inAliases = true;
        continue;
      }
      if (!inAliases) continue;
      if (!line.trim()) continue;
      if (!/^\s/.test(line)) break;
      const match = line.match(/^\s+([A-Za-z0-9_-]+)\s*:\s*['"][^'"]+['"]/);
      if (match) aliases.push(match[1]);
    }
    return aliases;
  }

  function aliasHint(cm) {
    const cursor = cm.getCursor();
    const before = cm.getLine(cursor.line).slice(0, cursor.ch);
    const match = before.match(/\$([A-Za-z0-9_-]*)$/);
    if (!match) return null;
    const typed = match[1].toLowerCase();
    const aliases = featureAliases().filter((alias) => alias.toLowerCase().startsWith(typed));
    if (!aliases.length) return null;
    return {
      list: aliases.map((alias) => ({
        text: alias,
        displayText: `$${alias}`,
        className: 'alias-completion',
      })),
      from: CodeMirror.Pos(cursor.line, cursor.ch - match[1].length),
      to: CodeMirror.Pos(cursor.line, cursor.ch),
    };
  }

  function resourceHint(cm) {
    const context = quoteContext(cm);
    if (!context) return null;
    const typed = context.typed.toLowerCase();
    const matches = resourcePaths.filter((path) => {
      const lower = path.toLowerCase();
      return !typed || lower.startsWith(typed) || lower.includes(typed);
    });
    if (!matches.length) return null;
    return {
      list: matches.map((path) => ({ text: path, displayText: path, className: 'file-completion' })),
      from: CodeMirror.Pos(context.line, context.open + 1),
      to: CodeMirror.Pos(context.line, context.to),
    };
  }

  function stepHint(cm) {
    const cursor = cm.getCursor();
    const before = cm.getLine(cursor.line).slice(0, cursor.ch);
    const match = before.match(/^(\s*)(Given|When|Then|And|But)\s+(.*)$/i);
    if (!match) return null;
    const typed = match[3];
    const normalized = typed.toLowerCase();
    const matches = stepDefinitions.filter((definition) =>
      definition.toLowerCase().startsWith(normalized) && definition.length > typed.length);
    if (!matches.length) return null;
    return {
      list: matches.map((definition) => ({
        text: definition.slice(typed.length),
        displayText: definition,
        className: 'step-completion',
      })),
      from: CodeMirror.Pos(cursor.line, cursor.ch),
      to: CodeMirror.Pos(cursor.line, cursor.ch),
    };
  }

  function keywordHint(cm) {
    const cursor = cm.getCursor();
    const before = cm.getLine(cursor.line).slice(0, cursor.ch);
    if (!/^\s*[A-Za-z]*$/.test(before)) return null;
    const typed = before.trim().toLowerCase();
    const list = STRUCTURE_HINTS.filter((hint) => !typed || hint.toLowerCase().startsWith(typed));
    if (!list.length) return null;
    const indent = (before.match(/^\s*/) || [''])[0].length;
    return {
      list: list.map((hint) => ({ text: hint, displayText: hint, className: 'structure-completion' })),
      from: CodeMirror.Pos(cursor.line, indent),
      to: CodeMirror.Pos(cursor.line, cursor.ch),
    };
  }

  function completionHint(cm) {
    return aliasHint(cm) || resourceHint(cm) || stepHint(cm) || keywordHint(cm) || { list: [] };
  }

  function scenarioHint(cm) {
    return completionHint(cm);
  }

  let lastTabAt = 0;
  let pendingTab = null;

  function inStepContext(cm) {
    const cursor = cm.getCursor();
    const before = cm.getLine(cursor.line).slice(0, cursor.ch);
    return /^\s*(Given|When|Then|And|But)\s+/i.test(before) || Boolean(quoteContext(cm));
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
      // The first Tab must not have changed the document for a quick
      // Tab+Tab. Cancel its deferred indentation and open completion instead.
      cancelPendingTab();
      const hint = completionHint(cm);
      if (hint && hint.list && hint.list.length) {
        cm.showHint({ hint: scenarioHint, completeSingle: false });
        return;
      }
      cm.execCommand('indentMore');
      return;
    }

    if (inStepContext(cm)) {
      const hint = completionHint(cm);
      if (hint && hint.list && hint.list.length) {
        cm.showHint({ hint: scenarioHint, completeSingle: false });
        return;
      }
    }

    // Defer indentation briefly so a quick second Tab can become a completion
    // shortcut without leaving an extra indent behind.
    cancelPendingTab();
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
    CodeMirror.defineSimpleMode('radar-scenario', {
      start: [
        { regex: /#.*$/, token: 'comment' },
        { regex: /^\s*(Feature|Scenario Outline|Scenario|Background|Before every feature|Aliases)\s*:/i, token: 'keyword' },
        { regex: /^\s*(Given|When|Then|And|But)\b/i, token: 'keyword' },
        { regex: /'.*?'|".*?"/, token: 'string' },
        { regex: /^\s*[A-Za-z][\w-]*\s*:/, token: 'property' },
        { regex: /@\w+/, token: 'atom' },
        { regex: /\b\d+(\.\d+)?\b/, token: 'number' },
      ],
    });
    CodeMirror.registerHelper('hint', 'radar-scenario', scenarioHint);
    editor = CodeMirror.fromTextArea(textarea, {
      mode: 'radar-scenario',
      readOnly: !draftId,
      theme: 'material-darker',
      lineNumbers: true,
      lineWrapping: true,
      indentUnit: 2,
      tabSize: 2,
      indentWithTabs: false,
      autoCloseBrackets: true,
      styleActiveLine: true,
      extraKeys: {
        'Tab': handleTab,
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
      if (!loaded || change.origin !== '+input') return;
      if (!change.text.join('').trim()) return;
      window.clearTimeout(autoHintTimer);
      autoHintTimer = window.setTimeout(() => {
        if (cm.state.completionActive) return;
        const hint = completionHint(cm);
        if (hint && hint.list && hint.list.length) {
          cm.showHint({ hint: scenarioHint, completeSingle: false });
        }
      }, 90);
    });
    editor.on('focus', () => editor.refresh());
    editor.setSize(null, 'min(62vh, 680px)');
    refreshEditor();
    window.addEventListener('resize', refreshEditor);
    if (document.fonts?.ready) {
      document.fonts.ready.then(refreshEditor);
    }
    if (document.fonts?.addEventListener) {
      document.fonts.addEventListener('loadingdone', refreshEditor);
    }
    [100, 350, 1000, 2000].forEach((delay) => window.setTimeout(refreshEditor, delay));
    window.RadarActiveEditor = {
      getValue: () => editor ? editor.getValue() : textarea.value,
      setValue: (value) => { if (editor) editor.setValue(value); else textarea.value = value; },
    };
  }

  async function load() {
    if (!featurePath) {
      showError('No feature selected. Open this page from a feature card.');
      setStatus('missing feature');
      return;
    }
    pathEl.textContent = featurePath;
    document.title = `Radar · ${featurePath.split('/').pop()}`;
    try {
      const response = await fetch(`/tests-api/api/feature/source?feature=${encodeURIComponent(featurePath)}`, { cache: 'no-store' });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      const data = body ? JSON.parse(body) : {};
      const content = data.content || '';
      nameEl.textContent = sourceName(content);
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
      loadHints();
    } catch (error) {
      showError(`Could not load feature: ${error.message}`);
      setStatus('load failed');
    }
  }

  function mountResources(projectId) {
    window.RadarResourcePanel?.mountTests(
      document.getElementById('resourcePanel'), projectId || 'radar-project', !draftId);
  }

  async function loadHints() {
    const [stepsResult, resourcesResult] = await Promise.allSettled([
      fetch('/tests-api/api/scansteps/steps', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
      fetch('/tests-api/api/feature/resources', { cache: 'no-store' }).then((response) => response.ok ? response.json() : []),
    ]);
    if (stepsResult.status === 'fulfilled') {
      stepDefinitions = (stepsResult.value || [])
        .flatMap((step) => step.stepDefinition || [])
        .filter(Boolean);
    }
    if (resourcesResult.status === 'fulfilled') {
      resourcePaths = (resourcesResult.value || []).filter(Boolean);
    }
  }

  async function save() {
    if (!loaded) return;
    if (!draftId) {
      setStatus('read-only · open a draft to edit');
      return;
    }
    if (!editor) {
      showError('Editor is not ready.');
      return;
    }
    clearError();
    saveBtn.disabled = true;
    setStatus('saving…');
    try {
      const response = await fetch('/tests-api/api/feature/source', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json', Accept: 'application/json' },
        body: JSON.stringify({ feature: featurePath, content: editor.getValue() }),
      });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      dirty = false;
      loaded = true;
      setStatus(`saved ${new Date().toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}`, 'is-saved');
    } catch (error) {
      showError(`Could not save feature: ${error.message}`);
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
