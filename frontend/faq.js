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
  const pages = [...document.querySelectorAll('.faq-page')];
  const links = [...document.querySelectorAll('.faq-tree-items a')];
  const pageLinks = links.filter((link) => !link.dataset.anchor);
  const groups = [...document.querySelectorAll('.faq-tree-group')];
  const byId = new Map(pages.map((page) => [page.id, page]));
  const order = pageLinks.map((link) => link.dataset.page);

  function setPager(kind, id) {
    const element = document.querySelector(`[data-pager="${kind}"]`);
    if (!id) {
      element.hidden = true;
      return;
    }
    element.hidden = false;
    element.setAttribute('href', `#${id}`);
    element.querySelector('.faq-pager-title').textContent = byId.get(id).dataset.title;
  }

  function show(id, { hash = true, scroll = true, anchor = null } = {}) {
    const page = byId.get(id) || pages[0];
    pages.forEach((item) => item.classList.toggle('active', item === page));

    links.forEach((link) => {
      const pageLink = link.dataset.page === page.id && !link.dataset.anchor;
      link.classList.toggle('active', pageLink);
      link.classList.toggle('sub-active', Boolean(anchor) && link.dataset.anchor === anchor);
    });

    const active = pageLinks.find((link) => link.dataset.page === page.id);
    if (active) {
      const group = active.closest('.faq-tree-group');
      group.classList.remove('collapsed');
      group.querySelector('.faq-tree-title').setAttribute('aria-expanded', 'true');
    }

    const index = order.indexOf(page.id);
    setPager('prev', index > 0 ? order[index - 1] : null);
    setPager('next', index < order.length - 1 ? order[index + 1] : null);

    document.title = `Radar · F.A.Q. · ${page.dataset.title}`;
    if (hash) {
      history.replaceState(null, '', `#${anchor || page.id}`);
    }
    if (anchor) {
      const target = document.getElementById(anchor);
      if (target) {
        target.scrollIntoView({ block: 'start' });
        return;
      }
    }
    if (scroll) {
      document.querySelector('.faq-shell').scrollIntoView({ block: 'start' });
    }
  }

  groups.forEach((group) => {
    const button = group.querySelector('.faq-tree-title');
    button.addEventListener('click', () => {
      const collapsed = group.classList.toggle('collapsed');
      button.setAttribute('aria-expanded', String(!collapsed));
    });
  });

  document.querySelectorAll('a[href^="#"]').forEach((link) => {
    const id = link.getAttribute('href').slice(1);
    if (byId.has(id)) {
      link.addEventListener('click', (event) => {
        event.preventDefault();
        show(id);
      });
    } else if (link.dataset.anchor) {
      link.addEventListener('click', (event) => {
        event.preventDefault();
        show(link.dataset.page, { anchor: link.dataset.anchor });
      });
    }
  });

  window.addEventListener('hashchange', () => {
    const id = window.location.hash.slice(1);
    if (byId.has(id)) {
      show(id);
      return;
    }
    const section = links.find((link) => link.dataset.anchor === id);
    if (section) {
      show(section.dataset.page, { anchor: id, hash: false });
    }
  });

  const initial = window.location.hash.slice(1);
  const section = links.find((link) => link.dataset.anchor === initial);
  if (section) {
    show(section.dataset.page, { hash: false, scroll: false, anchor: initial });
    history.replaceState(null, '', `#${initial}`);
  } else {
    show(initial || order[0] || 'overview', { hash: Boolean(initial), scroll: false });
  }
})();
