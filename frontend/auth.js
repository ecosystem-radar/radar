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

  const state = { session: null, mode: 'login' };
  const $ = (id) => document.getElementById(id);

  function topbarSlot() {
    let slot = document.querySelector('.topbar-auth');
    const topbar = document.querySelector('.topbar');
    if (!topbar) return null;
    if (!slot) {
      slot = document.createElement('div');
      slot.className = 'topbar-auth';
      topbar.appendChild(slot);
    }
    return slot;
  }

  function renderSlot() {
    const slot = topbarSlot();
    if (!slot || !state.session) return;
    if (state.session.authenticated) {
      slot.innerHTML = `<a class="auth-default" href="/settings.html#account">Default: ${escapeHtml(state.session.defaultProject || 'All projects')}</a><a class="auth-user" href="/settings.html#account"><span class="auth-dot"></span>${escapeHtml(state.session.userName)}</a>`;
    } else {
      slot.innerHTML = '<button class="btn btn-ghost auth-login" id="loginButton" type="button">Login</button>';
      $('loginButton')?.addEventListener('click', () => openDialog('login'));
    }
  }

  function dialogMarkup() {
    return `<dialog class="create-dialog auth-dialog" id="authDialog">
      <div class="create-dialog-body">
        <div class="create-dialog-head">
          <div><div class="eyebrow">RADAR ACCOUNT</div><h2 id="authTitle">Login</h2></div>
          <button class="icon-button" id="authClose" type="button" aria-label="Close"><svg class="icon"><use href="#i-x"/></svg></button>
        </div>
        <p class="auth-copy" id="authCopy"></p>
        <form id="authForm">
          <div class="auth-field" id="orgField" hidden><label for="authOrganization">Organization name</label><input id="authOrganization" autocomplete="organization"></div>
          <div class="auth-field" id="nameField" hidden><label for="authName">Your name</label><input id="authName" autocomplete="name"></div>
          <div class="auth-field"><label for="authEmail">Email</label><input id="authEmail" type="email" autocomplete="email"></div>
          <div class="create-error" id="authError" hidden></div>
          <div class="create-actions"><button class="btn btn-ghost" id="authCancel" type="button">Cancel</button><button class="btn btn-primary" id="authSubmit" type="submit">Continue</button></div>
        </form>
      </div>
    </dialog>`;
  }

  function ensureDialog() {
    if ($('authDialog')) return;
    document.body.insertAdjacentHTML('beforeend', dialogMarkup());
    $('authClose')?.addEventListener('click', closeDialog);
    $('authCancel')?.addEventListener('click', closeDialog);
    $('authForm')?.addEventListener('submit', submit);
    $('authDialog')?.addEventListener('cancel', (event) => {
      if (state.mode === 'register' && state.session?.needsRegistration) event.preventDefault();
    });
  }

  function openDialog(mode) {
    ensureDialog();
    state.mode = mode;
    const registration = mode === 'register';
    $('authTitle').textContent = registration ? 'Create your organization' : 'Login';
    $('authCopy').textContent = registration
      ? 'Set up the first organization and owner account.'
      : 'Enter the email linked to your Radar account.';
    $('orgField').hidden = !registration;
    $('nameField').hidden = !registration;
    $('authEmail').value = '';
    $('authOrganization').value = '';
    $('authName').value = '';
    $('authError').hidden = true;
    $('authClose').hidden = registration;
    $('authCancel').hidden = registration;
    $('authSubmit').textContent = registration ? 'Create' : 'Login';
    const dialog = $('authDialog');
    if (typeof dialog.showModal === 'function') dialog.showModal(); else dialog.setAttribute('open', '');
  }

  function closeDialog() {
    const dialog = $('authDialog');
    if (!dialog) return;
    if (state.mode === 'register' && state.session?.needsRegistration) return;
    if (typeof dialog.close === 'function') dialog.close(); else dialog.removeAttribute('open');
  }

  async function submit(event) {
    event.preventDefault();
    const registration = state.mode === 'register';
    const body = registration
      ? {
          organizationName: $('authOrganization').value,
          name: $('authName').value,
          email: $('authEmail').value,
        }
      : { email: $('authEmail').value };
    $('authError').hidden = true;
    $('authSubmit').disabled = true;
    try {
      const response = await fetch(`/api/auth/${registration ? 'register' : 'login'}`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(body),
      });
      if (!response.ok) {
        let message = `Request failed (${response.status})`;
        try { const data = await response.json(); message = data.message || data.error || message; } catch { /* ignore */ }
        throw new Error(message);
      }
      window.location.reload();
    } catch (error) {
      $('authError').hidden = false;
      $('authError').textContent = error.message || String(error);
      $('authSubmit').disabled = false;
    }
  }

  async function load() {
    try {
      const response = await fetch('/api/auth/status');
      state.session = await response.json();
      renderSlot();
      ensureDialog();
      if (state.session.needsRegistration) {
        openDialog('register');
      }
    } catch {
      // The control room still works when radar-central is unavailable.
    }
  }

  function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g, (char) => ({
      '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;',
    }[char]));
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', load);
  } else {
    load();
  }
})();
