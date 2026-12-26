/* FarmSetu - API client and small UI helpers (no external libraries). */
(function (global) {
  'use strict';

  // ------------------------------------------------------------------ helpers
  const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  const money = (n) => {
    const x = Number(n || 0);
    return '₹' + x.toLocaleString('en-IN', { minimumFractionDigits: Number.isInteger(x) ? 0 : 2, maximumFractionDigits: 2 });
  };
  const qty = (n) => Number(n || 0).toLocaleString('en-IN', { maximumFractionDigits: 3 });

  const parseDate = (s) => {
    if (!s) return null;
    if (/^\d{4}-\d{2}-\d{2}$/.test(s)) { const [y, m, d] = s.split('-').map(Number); return new Date(y, m - 1, d); }
    // The server sends date-times without a zone; it runs on Indian time (Asia/Kolkata), so read them as IST.
    if (typeof s === 'string' && /^\d{4}-\d{2}-\d{2}T[\d:.]+$/.test(s)) return new Date(s + '+05:30');
    return new Date(s);
  };
  const dateFmt = (s) => { const d = parseDate(s); return d ? d.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }) : ''; };
  const dateTimeFmt = (s) => { const d = parseDate(s); return d ? d.toLocaleString('en-IN', { day: 'numeric', month: 'short', year: 'numeric', hour: 'numeric', minute: '2-digit' }) : ''; };
  /** "2 h 15 min", "40 min" or "any moment now": how long until the given date-time. */
  const timeLeft = (s) => {
    const d = parseDate(s);
    if (!d) return '';
    const mins = Math.round((d.getTime() - Date.now()) / 60000);
    if (mins <= 0) return 'any moment now';
    if (mins < 60) return mins + ' min';
    const h = Math.floor(mins / 60), r = mins % 60;
    return h + ' h' + (r ? ' ' + r + ' min' : '');
  };
  const todayISO = () => { const d = new Date(); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };
  const addDaysISO = (iso, days) => { const d = parseDate(iso); d.setDate(d.getDate() + days); return d.getFullYear() + '-' + String(d.getMonth() + 1).padStart(2, '0') + '-' + String(d.getDate()).padStart(2, '0'); };
  const qs = (name) => new URLSearchParams(location.search).get(name);
  const $ = (sel, root) => (root || document).querySelector(sel);
  const $$ = (sel, root) => Array.from((root || document).querySelectorAll(sel));
  const label = (s) => String(s || '').toLowerCase().replace(/_/g, ' ').replace(/^\w/, (c) => c.toUpperCase());

  /** Event delegation: on(root, 'click', '[data-action]', (event, element) => ...) */
  function on(root, type, selector, handler) {
    root.addEventListener(type, (e) => {
      const el = e.target.closest(selector);
      if (el && root.contains(el)) handler(e, el);
    });
  }

  // ------------------------------------------------------------------ API client
  class ApiError extends Error {
    constructor(status, message, fields) { super(message); this.status = status; this.fields = fields || {}; }
  }

  const cookie = (name) => {
    const m = document.cookie.match(new RegExp('(?:^|; )' + name + '=([^;]*)'));
    return m ? decodeURIComponent(m[1]) : null;
  };

  async function ensureCsrf() {
    if (!cookie('XSRF-TOKEN')) await fetch('/api/auth/me', { credentials: 'same-origin' });
  }

  async function request(method, url, body) {
    const headers = { Accept: 'application/json' };
    const init = { method, headers, credentials: 'same-origin' };
    if (method !== 'GET') {
      await ensureCsrf();
      const token = cookie('XSRF-TOKEN');
      if (token) headers['X-XSRF-TOKEN'] = token;
    }
    if (body instanceof FormData) {
      init.body = body; // the browser sets the multipart boundary itself
    } else if (body !== undefined) {
      headers['Content-Type'] = 'application/json';
      init.body = JSON.stringify(body);
    }
    let res;
    try { res = await fetch(url, init); } catch (e) {
      throw new ApiError(0, 'Cannot reach the server. Please check your connection and try again.');
    }
    let data = null;
    const text = await res.text();
    if (text) { try { data = JSON.parse(text); } catch (e) { data = null; } }
    if (!res.ok) {
      const msg = (data && (data.message || data.detail)) || ('Something went wrong (error ' + res.status + ').');
      if (res.status === 401 && global.FS_AUTH_PAGE) {
        location.href = '/login.html?next=' + encodeURIComponent(location.pathname + location.search);
      }
      throw new ApiError(res.status, msg, data && data.fieldErrors);
    }
    return data;
  }

  const API = {
    get: (url) => request('GET', url),
    post: (url, body) => request('POST', url, body === undefined ? {} : body),
    put: (url, body) => request('PUT', url, body),
    patch: (url, body) => request('PATCH', url, body),
    del: (url) => request('DELETE', url),
    upload: (url, formData) => request('POST', url, formData),
    query: (url, params) => {
      const p = new URLSearchParams();
      Object.entries(params || {}).forEach(([k, v]) => { if (v !== undefined && v !== null && v !== '') p.set(k, v); });
      const s = p.toString();
      return request('GET', s ? url + '?' + s : url);
    },
  };

  // ------------------------------------------------------------------ toast / modal
  function toast(message, type) {
    let box = $('.toasts');
    if (!box) { box = document.createElement('div'); box.className = 'toasts'; box.setAttribute('aria-live', 'polite'); document.body.appendChild(box); }
    const t = document.createElement('div');
    t.className = 'toast ' + (type || '');
    t.textContent = message;
    box.appendChild(t);
    setTimeout(() => t.remove(), type === 'error' ? 6000 : 3500);
  }

  /** actions: [{label, cls, value, onClick(overlay, close) -> false keeps the dialog open}] */
  function modal({ title, html, actions, wide, onOpen }) {
    return new Promise((resolve) => {
      const ov = document.createElement('div');
      ov.className = 'overlay';
      ov.setAttribute('role', 'dialog');
      ov.setAttribute('aria-modal', 'true');
      ov.innerHTML = '<div class="modal' + (wide ? ' wide' : '') + '"><h3>' + esc(title) + '</h3><div class="modal-body">' + (html || '') + '</div><div class="actions"></div></div>';
      const onKey = (e) => { if (e.key === 'Escape') close(null); };
      const close = (val) => { document.removeEventListener('keydown', onKey); ov.remove(); resolve(val); };
      const bar = $('.actions', ov);
      (actions || []).forEach((a) => {
        const b = document.createElement('button');
        b.type = 'button';
        b.className = 'btn ' + (a.cls || 'btn-ghost');
        b.textContent = a.label;
        b.addEventListener('click', async () => {
          if (a.onClick) {
            b.disabled = true;
            let keep;
            try { keep = await a.onClick(ov, close); } finally { b.disabled = false; }
            if (keep === false) return;
          }
          close(a.value);
        });
        bar.appendChild(b);
      });
      document.addEventListener('keydown', onKey);
      ov.addEventListener('mousedown', (e) => { if (e.target === ov) close(null); });
      document.body.appendChild(ov);
      if (onOpen) onOpen(ov, close);
      const first = $('input:not([type=hidden]),textarea,select', ov) || $('.actions .btn:last-child', ov);
      if (first) first.focus();
    });
  }

  function confirmDialog(title, message, opts) {
    const o = opts || {};
    return modal({
      title, html: '<p>' + esc(message) + '</p>',
      actions: [
        { label: o.cancelLabel || 'Cancel', cls: 'btn-ghost', value: false },
        { label: o.confirmLabel || 'Confirm', cls: o.danger ? 'btn-danger' : 'btn-primary', value: true },
      ],
    }).then((v) => v === true);
  }

  /** Asks for a line of text. Resolves with the typed text, or null when cancelled. */
  async function ask(title, labelText, opts) {
    let typed = null;
    const o = Object.assign({}, opts);
    const field = o.multiline
      ? '<textarea id="prompt-input" maxlength="' + (o.maxLength || 500) + '" placeholder="' + esc(o.placeholder || '') + '"></textarea>'
      : '<input type="text" id="prompt-input" maxlength="' + (o.maxLength || 500) + '" placeholder="' + esc(o.placeholder || '') + '">';
    const result = await modal({
      title,
      html: (o.intro ? '<p class="muted">' + esc(o.intro) + '</p>' : '') + '<div class="field"><label for="prompt-input"' + (o.required ? ' class="req"' : '') + '>' + esc(labelText) + '</label>' + field + '<div class="field-error" id="prompt-err"></div></div>',
      actions: [
        { label: o.cancelLabel || 'Cancel', cls: 'btn-ghost', value: null },
        {
          label: o.confirmLabel || 'Submit', cls: o.danger ? 'btn-danger' : 'btn-primary', value: 'ok',
          onClick: (ov) => {
            const v = $('#prompt-input', ov).value.trim();
            if (o.required && !v) { $('#prompt-err', ov).textContent = 'This field is required.'; return false; }
            typed = v;
            return true;
          },
        },
      ],
    });
    return result === 'ok' ? typed : null;
  }

  /** Runs fn while the button is disabled (prevents double submits). */
  async function busy(btn, fn) {
    if (btn) btn.disabled = true;
    try { return await fn(); } finally { if (btn) btn.disabled = false; }
  }

  /** Shows API field errors next to inputs named like the field (id = prefix + field). */
  function showFieldErrors(form, err) {
    $$('.field-error.api', form).forEach((n) => n.remove());
    $$('.invalid', form).forEach((n) => n.classList.remove('invalid'));
    Object.entries(err.fields || {}).forEach(([name, msg]) => {
      const leaf = name.split('.').pop();
      const input = form.querySelector('[name="' + name + '"], [name="' + leaf + '"]');
      if (input) {
        input.classList.add('invalid');
        const note = document.createElement('div');
        note.className = 'field-error api';
        note.textContent = msg;
        (input.closest('.affix') || input).insertAdjacentElement('afterend', note);
      }
    });
  }

  global.FS = {
    esc, money, qty, dateFmt, dateTimeFmt, timeLeft, todayISO, addDaysISO, qs, $, $$, on, label,
    API, ApiError, toast, modal, confirm: confirmDialog, ask, busy, showFieldErrors,
  };
})(window);
