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
      const catalogResponse = await fetch('/hub-api/extensions/units/catalog.json', { cache: 'no-store' });
      if (!catalogResponse.ok) throw new Error(`HTTP ${catalogResponse.status}`);
      const catalog = await catalogResponse.json();
      const entry = (catalog.units || []).find((item) => item.name === unit);
      if (!entry?.source) throw new Error('unit source is not published');
      const response = await fetch(`/hub-api/extensions/${entry.source}`, { cache: 'no-store' });
      const content = await response.text();
      if (!response.ok) throw new Error(content || `HTTP ${response.status}`);
      if (editor) editor.setValue(content); else textarea.value = content;
      if (editor) editor.refresh();
    } catch (error) {
      showError(`Could not load eco unit definition: ${error.message}`);
    }
  }

  init();
  load();
})();
