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

  const page = document.body.dataset.page;
  const config = {
    'feature-edit': { key: 'feature', url: '/tests-api/api/feature/source', back: '/features.html', label: 'feature' },
    'plan-edit': { key: 'plan', url: '/tests-api/api/feature/plan/source', back: '/scan-plans.html', label: 'plan' },
    'ecosystem-edit': { key: 'ecosystem', url: '/launcher-api/api/ecosystems/source', back: '/ecosystems.html', label: 'ecosystem' },
  }[page];
  if (!config) return;

  const $ = (id) => document.getElementById(id);
  const target = new URLSearchParams(window.location.search).get(config.key) || '';
  const button = $('removeItemBtn');
  const dialog = $('removeItemDialog');
  const name = $('removeItemName');
  const error = $('removeItemError');
  const confirm = $('removeItemConfirm');
  if (!button || !dialog) return;

  const close = () => {
    if (typeof dialog.close === 'function') dialog.close();
    else dialog.removeAttribute('open');
  };

  button.addEventListener('click', () => {
    name.textContent = target;
    error.hidden = true;
    if (typeof dialog.showModal === 'function') dialog.showModal();
    else dialog.setAttribute('open', '');
  });
  $('removeItemCancel')?.addEventListener('click', close);
  dialog.addEventListener('click', (event) => {
    if (event.target === dialog) close();
  });
  confirm?.addEventListener('click', async () => {
    error.hidden = true;
    confirm.disabled = true;
    try {
      const response = await fetch(`${config.url}?${config.key}=${encodeURIComponent(target)}`, {
        method: 'DELETE',
        headers: { Accept: 'application/json' },
      });
      if (!response.ok) {
        const text = await response.text();
        let detail = text;
        try { detail = JSON.parse(text).error || JSON.parse(text).message || text; } catch { /* plain response */ }
        throw new Error(detail || `HTTP ${response.status}`);
      }
      window.location.href = config.back;
    } catch (err) {
      error.hidden = false;
      error.textContent = err.message || String(err);
      confirm.disabled = false;
    }
  });
})();
