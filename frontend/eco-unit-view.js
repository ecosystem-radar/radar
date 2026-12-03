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
  const unit = params.get('unit') || '';
  const textarea = document.getElementById('unitEditor');
  const nameEl = document.getElementById('unitName');
  const pathEl = document.getElementById('unitPath');
  const errorEl = document.getElementById('unitError');
  let editor = null;

  function showError(message) {
    errorEl.hidden = false;
    errorEl.textContent = message;
  }

  function init() {
    if (typeof CodeMirror === 'undefined') {
      textarea.readOnly = true;
      return;
    }
    editor = CodeMirror.fromTextArea(textarea, {
      mode: 'yaml',
      theme: 'material-darker',
      lineNumbers: true,
      lineWrapping: true,
      readOnly: true,
      cursorBlinkRate: -1,
    });
    editor.setSize(null, 'min(65vh, 700px)');
    editor.refresh();
  }

  async function load() {
    if (!unit) {
      showError('No step selected.');
      nameEl.textContent = 'Unknown step';
      return;
    }
    nameEl.textContent = unit;
    pathEl.textContent = `eco unit · ${unit}`;
    document.title = `Radar · ${unit}`;
    try {
      const response = await fetch(`/launcher-api/api/units/${encodeURIComponent(unit)}/source`, { cache: 'no-store' });
      const body = await response.text();
      if (!response.ok) throw new Error(body || `HTTP ${response.status}`);
      const data = body ? JSON.parse(body) : {};
      if (editor) editor.setValue(data.content || ''); else textarea.value = data.content || '';
      if (editor) editor.refresh();
    } catch (error) {
      showError(`Could not load eco unit definition: ${error.message}`);
    }
  }

  init();
  load();
})();
