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
  const $ = (id) => document.getElementById(id);
  let session = null;

  function showTab(name) {
    const tabs = ['general', 'account', 'tokens'];
    const active = tabs.includes(name) ? name : 'general';
    tabs.forEach((tab) => {
      const panel = $(`${tab}Panel`);
      if (panel) panel.hidden = tab !== active;
      $(`${tab}Tab`)?.classList.toggle('active', tab === active);
    });
    history.replaceState(null, '', `#${active}`);
  }

  async function load() {
    try {
      const response = await fetch('/api/auth/status');
      session = await response.json();
      $('settingsUserName').textContent = session.userName || 'Not logged in';
      $('settingsEmail').textContent = session.email || '—';
      $('settingsOrganization').textContent = session.organizationName || '—';
      $('settingsOrganizationId').textContent = session.organizationId || '—';
      $('settingsDefaultProject').textContent = session.defaultProject || 'All projects';
      $('logoutButton').hidden = !session.authenticated;
    } catch (error) {
      $('settingsError').hidden = false;
      $('settingsError').textContent = error.message;
    }
  }

  async function loadToken() {
    try {
      const response = await fetch('/api/openapi-token', { cache: 'no-store' });
      if (response.status === 401) {
        $('tokenStatus').textContent = 'Sign in to store your token.';
        $('tokenSaveButton').disabled = true;
        return;
      }
      if (response.status === 204) {
        $('tokenStatus').textContent = 'No token yet. The AI console will ask for one.';
        return;
      }
      if (!response.ok) throw new Error(`HTTP ${response.status}`);
      const body = await response.json();
      $('openapiTokenInput').value = body.token || '';
      $('openapiBaseUrlInput').value = body.baseUrl || '';
      $('openapiProviderTypeInput').value = body.providerType || 'openai';
      $('openapiModelInput').value = body.model || '';
      $('openapiTemperatureInput').value = body.temperature ?? 0;
      $('tokenStatus').textContent = body.updatedAt
        ? `Saved ${new Date(body.updatedAt).toLocaleString()}`
        : 'Saved';
    } catch (error) {
      $('tokenStatus').textContent = 'Could not load the token.';
    }
  }

  async function saveToken() {
    const token = $('openapiTokenInput').value.trim();
    const baseUrl = $('openapiBaseUrlInput').value.trim();
    const providerType = $('openapiProviderTypeInput').value;
    const model = $('openapiModelInput').value.trim();
    const temperature = Number($('openapiTemperatureInput').value || 0);
    $('tokenError').hidden = true;
    if (!baseUrl) {
      $('tokenError').hidden = false;
      $('tokenError').textContent = 'Enter the provider URL first.';
      return;
    }
    if (!model) {
      $('tokenError').hidden = false;
      $('tokenError').textContent = 'Enter the model name.';
      return;
    }
    if (!token) {
      $('tokenError').hidden = false;
      $('tokenError').textContent = 'Enter a token first.';
      return;
    }
    $('tokenSaveButton').disabled = true;
    try {
      const response = await fetch('/api/openapi-token', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ token, baseUrl, providerType, model, temperature }),
      });
      if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
      const body = await response.json();
      $('openapiTokenInput').value = body.token || token;
      $('openapiBaseUrlInput').value = body.baseUrl || baseUrl;
      $('openapiModelInput').value = body.model || model;
      $('openapiProviderTypeInput').value = body.providerType || providerType;
      $('openapiTemperatureInput').value = body.temperature ?? temperature;
      $('tokenStatus').textContent = `Saved ${new Date(body.updatedAt || Date.now()).toLocaleString()}`;
    } catch (error) {
      $('tokenError').hidden = false;
      $('tokenError').textContent = error.message || 'Could not save the token.';
    } finally {
      $('tokenSaveButton').disabled = false;
    }
  }

  async function deleteToken() {
    $('tokenError').hidden = true;
    try {
      const response = await fetch('/api/openapi-token', { method: 'DELETE' });
      if (!response.ok) throw new Error((await response.text()) || `HTTP ${response.status}`);
      $('openapiTokenInput').value = '';
      $('openapiBaseUrlInput').value = '';
      $('openapiModelInput').value = '';
      $('openapiTemperatureInput').value = 0;
      $('tokenStatus').textContent = 'Token removed. The AI console will ask for one again.';
    } catch (error) {
      $('tokenError').hidden = false;
      $('tokenError').textContent = error.message || 'Could not remove the token.';
    }
  }

  function toggleTokenVisibility() {
    const input = $('openapiTokenInput');
    const reveal = input.type === 'password';
    input.type = reveal ? 'text' : 'password';
    $('tokenRevealButton').textContent = reveal ? 'Hide' : 'Show';
  }

  async function logout() {
    await fetch('/api/auth/logout', { method: 'POST' });
    window.location.reload();
  }

  $('generalTab')?.addEventListener('click', () => showTab('general'));
  $('accountTab')?.addEventListener('click', () => showTab('account'));
  $('tokensTab')?.addEventListener('click', () => showTab('tokens'));
  $('logoutButton')?.addEventListener('click', logout);
  $('tokenSaveButton')?.addEventListener('click', saveToken);
  $('tokenDeleteButton')?.addEventListener('click', deleteToken);
  $('tokenRevealButton')?.addEventListener('click', toggleTokenVisibility);
  load();
  loadToken();
  showTab((window.location.hash || '#general').slice(1));
})();
