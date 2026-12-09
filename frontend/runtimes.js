(() => {
  'use strict';
  const $ = (id) => document.getElementById(id);
  const escapeHtml = (value) => String(value ?? '').replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;').replaceAll('"', '&quot;').replaceAll("'", '&#39;');

  async function api(path, options = {}) {
    const response = await fetch(path, { cache: 'no-store', headers: { Accept: 'application/json', 'Content-Type': 'application/json', ...(options.headers || {}) }, ...options });
    const text = await response.text();
    const body = text ? JSON.parse(text) : null;
    if (!response.ok) throw new Error(body?.message || body?.error || `HTTP ${response.status}`);
    return body;
  }

  function showError(message) {
    const el = $('runtimeError');
    el.hidden = !message;
    el.textContent = message || '';
  }

  function render(items) {
    $('runtimeCount').textContent = `${items.length} runtime${items.length === 1 ? '' : 's'}`;
    $('runtimeRows').innerHTML = items.map((item) => `
      <tr>
        <td><code>${escapeHtml(item.name)}</code><br><span class="runtime-built-in">@${escapeHtml(item.version)}</span></td>
        <td><code>${escapeHtml(item.image)}</code></td>
        <td>${item.port}</td>
        <td>${escapeHtml(item.description || '—')}</td>
        <td><span class="${item.builtIn ? 'runtime-built-in' : 'runtime-custom'}">${item.builtIn ? 'build' : 'custom'}</span></td>
        <td>${item.builtIn ? '' : `<button class="runtime-delete" data-delete="${escapeHtml(item.id)}" title="Delete runtime">delete</button>`}</td>
      </tr>`).join('') || '<tr><td colspan="6">No runtimes available.</td></tr>';
    document.querySelectorAll('[data-delete]').forEach((button) => button.addEventListener('click', () => remove(button.dataset.delete)));
  }

  async function load() {
    showError('');
    try { render(await api('/api/runtimes')); }
    catch (error) { showError(error.message); }
  }

  async function remove(id) {
    if (!window.confirm('Delete this custom runtime?')) return;
    try { await api(`/api/runtimes/${encodeURIComponent(id)}`, { method: 'DELETE' }); await load(); }
    catch (error) { showError(error.message); }
  }

  $('runtimeForm').addEventListener('submit', async (event) => {
    event.preventDefault();
    showError('');
    try {
      await api('/api/runtimes', { method: 'POST', body: JSON.stringify({
        name: $('runtimeName').value.trim(), version: $('runtimeVersion').value.trim(),
        image: $('runtimeImage').value.trim(), port: Number($('runtimePort').value) || 8000,
        description: $('runtimeDescription').value.trim(),
      }) });
      event.target.reset();
      $('runtimePort').value = '8000';
      await load();
    } catch (error) { showError(error.message); }
  });

  load();
})();
