/* FarmSetu - shared header/footer, login guard and notifications. */
(function (global) {
  'use strict';
  const { esc, API, $, on, dateTimeFmt } = global.FS;

  const LINKS = {
    PUBLIC: [
      ['home', '/index.html', 'Home'], ['browse', '/products.html', 'Browse Crops'],
      ['about', '/about.html', 'About'], ['contact', '/contact.html', 'Contact'],
    ],
    FARMER: [
      ['dashboard', '/farmer/dashboard.html', 'Dashboard'], ['add', '/farmer/add-product.html', 'Add Crop'],
      ['products', '/farmer/products.html', 'My Crops'], ['orders', '/farmer/orders.html', 'Orders'],
      ['sales', '/farmer/sales.html', 'Sales History'], ['profile', '/farmer/profile.html', 'Profile'],
    ],
    BUYER: [
      ['dashboard', '/buyer/dashboard.html', 'Dashboard'], ['browse', '/products.html', 'Browse Crops'],
      ['cart', '/buyer/cart.html', 'Cart'], ['orders', '/buyer/orders.html', 'My Orders'],
      ['profile', '/buyer/profile.html', 'Profile'],
    ],
    ADMIN: [
      ['dashboard', '/admin/dashboard.html', 'Dashboard'], ['farmers', '/admin/farmers.html', 'Farmers'],
      ['buyers', '/admin/buyers.html', 'Buyers'], ['products', '/admin/products.html', 'Products'],
      ['orders', '/admin/orders.html', 'Orders'], ['reports', '/admin/reports.html', 'Reports'],
    ],
  };
  const HOME = { FARMER: '/farmer/dashboard.html', BUYER: '/buyer/dashboard.html', ADMIN: '/admin/dashboard.html' };

  const Layout = { user: null, profile: null, home: (role) => HOME[role] || '/index.html' };

  async function loadUser() {
    try {
      const me = await API.get('/api/auth/me');
      return me.authenticated ? me.user : null;
    } catch (e) { return null; }
  }

  function headerHtml(user, active, cartCount) {
    const role = user ? user.role : 'PUBLIC';
    const links = (LINKS[role] || LINKS.PUBLIC).map(([key, href, text]) => {
      const count = key === 'cart' && cartCount > 0 ? '<span class="count" id="cart-count">' + cartCount + '</span>' : (key === 'cart' ? '<span class="count hidden" id="cart-count">0</span>' : '');
      return '<a href="' + href + '"' + (key === active ? ' class="active" aria-current="page"' : '') + '>' + esc(text) + count + '</a>';
    }).join('');

    let actions;
    if (user) {
      const initial = esc((user.fullName || '?').trim().charAt(0).toUpperCase());
      actions =
        '<div class="notif-wrap"><button class="bell" id="bell" aria-label="Notifications" aria-expanded="false">🔔<span class="dot hidden" id="bell-dot">0</span></button>' +
        '<div class="notif-panel hidden" id="notif-panel"></div></div>' +
        '<div class="user-chip"><span class="avatar">' + initial + '</span><span class="name">' + esc(user.fullName.split(' ')[0]) + '</span></div>' +
        '<button class="btn btn-ghost btn-sm" id="logout-btn">Log out</button>';
    } else {
      actions = '<a class="btn btn-ghost btn-sm" href="/login.html">Log in</a><a class="btn btn-accent btn-sm" href="/register.html">Register</a>';
    }
    return '<header class="site-header"><div class="container bar">' +
      '<a class="brand" href="' + (user ? HOME[user.role] : '/index.html') + '" aria-label="FarmSetu home"><img src="/images/logo.png" alt="FarmSetu - Bridging Farms &amp; Markets" width="68" height="74"></a>' +
      '<nav class="nav" id="main-nav" aria-label="Main">' + links + '</nav>' +
      '<div class="header-actions">' + actions + '</div>' +
      '<button class="nav-toggle" id="nav-toggle" aria-label="Menu" aria-expanded="false">☰</button>' +
      '</div></header>';
  }

  function footerHtml() {
    return '<footer class="site-footer"><div class="container">' +
      '<div class="footer-grid">' +
      '<div><span class="footer-logo"><img src="/images/logo.png" alt="FarmSetu logo" width="120" height="130"></span>' +
      '<p style="margin-top:12px">A direct marketplace that connects farmers with the people who buy their crops.</p></div>' +
      '<div><h4>Explore</h4><a href="/index.html">Home</a><a href="/products.html">Browse crops</a><a href="/about.html">About us</a><a href="/contact.html">Contact us</a></div>' +
      '<div><h4>Join FarmSetu</h4><a href="/register.html?role=FARMER">Sell as a farmer</a><a href="/register.html?role=BUYER">Buy as a customer</a><a href="/login.html">Log in</a></div>' +
      '</div>' +
      '<div class="footer-bottom">© ' + new Date().getFullYear() + ' FarmSetu. Payments are Cash on Delivery only.' +
      ' Map data © <a style="display:inline" href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a> contributors.</div>' +
      '</div></footer>';
  }

  // ------------------------------------------------------------------ password eye button
  const EYE = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7S2 12 2 12z"/><circle cx="12" cy="12" r="3"/></svg>';
  const EYE_OFF = '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="M17.94 17.94A10.5 10.5 0 0 1 12 19C5.6 19 2 12 2 12a18.5 18.5 0 0 1 5.06-5.94"/><path d="M9.9 4.24A9.7 9.7 0 0 1 12 4c6.4 0 10 8 10 8a18.6 18.6 0 0 1-2.16 3.19"/><path d="M14.12 14.12A3 3 0 1 1 9.88 9.88"/><path d="M1 1l22 22"/></svg>';

  /** Puts an eye button inside every password box that does not have one yet (shows or hides the password). */
  function enhancePasswords(root) {
    (root || document).querySelectorAll('input[type=password]:not([data-pw])').forEach((input) => {
      input.dataset.pw = '1';
      const wrap = document.createElement('div');
      wrap.className = 'pw-field';
      input.parentNode.insertBefore(wrap, input);
      wrap.appendChild(input);
      const btn = document.createElement('button');
      btn.type = 'button';
      btn.className = 'pw-eye';
      btn.setAttribute('aria-label', 'Show password');
      btn.setAttribute('aria-pressed', 'false');
      btn.innerHTML = EYE;
      btn.addEventListener('click', () => {
        const show = input.type === 'password';
        input.type = show ? 'text' : 'password';
        btn.innerHTML = show ? EYE_OFF : EYE;
        btn.setAttribute('aria-label', show ? 'Hide password' : 'Show password');
        btn.setAttribute('aria-pressed', String(show));
        input.focus();
      });
      wrap.appendChild(btn);
    });
  }
  // password boxes inside dialogs that open later get the eye too
  new MutationObserver(() => enhancePasswords(document)).observe(document.documentElement, { childList: true, subtree: true });

  // ------------------------------------------------------------------ notifications
  async function refreshBell() {
    const dot = $('#bell-dot');
    if (!dot) return;
    try {
      const { count } = await API.get('/api/notifications/unread-count');
      dot.textContent = count > 99 ? '99+' : count;
      dot.classList.toggle('hidden', !count);
    } catch (e) { /* the bell is a convenience; ignore failures */ }
  }

  async function openPanel() {
    const panel = $('#notif-panel');
    const bell = $('#bell');
    if (!panel.classList.contains('hidden')) { panel.classList.add('hidden'); bell.setAttribute('aria-expanded', 'false'); return; }
    panel.innerHTML = '<header>Notifications</header><div class="notif-item muted">Loading…</div>';
    panel.classList.remove('hidden');
    bell.setAttribute('aria-expanded', 'true');
    try {
      const list = await API.get('/api/notifications');
      const rows = list.length
        ? list.map((n) => '<a class="notif-item' + (n.read ? '' : ' unread') + '" href="' + esc(n.link || '#') + '" data-id="' + n.id + '">' + esc(n.message) + '<small>' + esc(dateTimeFmt(n.createdAt)) + '</small></a>').join('')
        : '<div class="notif-item muted">No notifications yet.</div>';
      panel.innerHTML = '<header>Notifications <button class="link-btn small" id="read-all">Mark all read</button></header>' + rows;
    } catch (e) {
      panel.innerHTML = '<header>Notifications</header><div class="notif-item">Could not load notifications.</div>';
    }
  }

  function wireHeader() {
    const nav = $('#main-nav');
    const toggle = $('#nav-toggle');
    toggle.addEventListener('click', () => {
      const open = nav.classList.toggle('open');
      toggle.setAttribute('aria-expanded', String(open));
    });
    const logout = $('#logout-btn');
    if (logout) {
      logout.addEventListener('click', async () => {
        try { await API.post('/api/auth/logout'); } catch (e) { /* session may already be gone */ }
        location.href = '/index.html';
      });
    }
    const bell = $('#bell');
    if (bell) {
      bell.addEventListener('click', (e) => { e.stopPropagation(); openPanel(); });
      document.addEventListener('click', (e) => {
        const panel = $('#notif-panel');
        if (panel && !panel.classList.contains('hidden') && !panel.contains(e.target)) { panel.classList.add('hidden'); bell.setAttribute('aria-expanded', 'false'); }
      });
      on(document, 'click', '#read-all', async (e) => {
        e.stopPropagation();
        try { await API.post('/api/notifications/read-all'); } catch (err) { return; }
        document.querySelectorAll('.notif-item.unread').forEach((n) => n.classList.remove('unread'));
        refreshBell();
      });
      on(document, 'click', '.notif-item[data-id]', (e, el) => {
        // fire-and-forget: the link navigates away immediately
        API.post('/api/notifications/' + el.dataset.id + '/read').catch(() => {});
      });
      refreshBell();
      setInterval(refreshBell, 60000);
    }
  }

  /**
   * Call once per page.
   * @param {{require?: 'FARMER'|'BUYER'|'ADMIN', active?: string}} opts
   *   require - the role this page is for; other visitors are sent to the login page / their own home.
   */
  Layout.init = async function (opts) {
    const o = opts || {};
    if (o.require) global.FS_AUTH_PAGE = true;
    const user = await loadUser();
    Layout.user = user;

    if (o.require) {
      if (!user) { location.replace('/login.html?next=' + encodeURIComponent(location.pathname + location.search)); return new Promise(() => {}); }
      if (user.role !== o.require) { location.replace(HOME[user.role] || '/index.html'); return new Promise(() => {}); }
    }

    let cartCount = 0;
    if (user && user.role === 'BUYER') {
      try { cartCount = (await API.get('/api/cart')).items.length; } catch (e) { cartCount = 0; }
      try { Layout.profile = await API.get('/api/profile'); } catch (e) { Layout.profile = null; }
    }
    const header = $('#app-header');
    const footer = $('#app-footer');
    if (header) { header.innerHTML = headerHtml(user, o.active, cartCount); wireHeader(); }
    if (footer) footer.innerHTML = footerHtml();
    enhancePasswords(document);
    return user;
  };

  Layout.setCartCount = function (n) {
    const el = $('#cart-count');
    if (!el) return;
    el.textContent = n;
    el.classList.toggle('hidden', !n);
  };

  global.Layout = Layout;
})(window);
