/*
 * FarmSetu - free location lookup: OpenStreetMap Nominatim search and the browser's GPS. No map image is shown.
 * No API key and no billing. Nominatim's usage policy asks for light, user-triggered use,
 * so every lookup here happens only when the user clicks / searches (never in the background).
 */
(function (global) {
  'use strict';
  const { esc, $ } = global.FS;

  function currentPosition() {
    return new Promise((resolve, reject) => {
      if (!navigator.geolocation) { reject(new Error('Your browser does not support location.')); return; }
      navigator.geolocation.getCurrentPosition(
        (p) => resolve({ lat: p.coords.latitude, lon: p.coords.longitude }),
        (err) => reject(new Error(err.code === 1 ? 'Location permission was denied. You can search for your place instead.' : 'Could not get your location.')),
        { enableHighAccuracy: false, timeout: 15000, maximumAge: 300000 }
      );
    });
  }

  async function nominatim(path, params) {
    const url = 'https://nominatim.openstreetmap.org/' + path + '?' + new URLSearchParams(Object.assign({ format: 'jsonv2', addressdetails: 1 }, params));
    const res = await fetch(url, { headers: { Accept: 'application/json' } });
    if (!res.ok) throw new Error('Location search is not available right now.');
    return res.json();
  }

  // ------------------------------------------------------------------ address form
  /**
   * Builds the full address form (location is taken from search / GPS, no map is drawn) inside `container`.
   * opts: { initial, showDefault, submitLabel, onSubmit(data) -> Promise, onCancel }
   * Every field stays editable: the map only pre-fills them.
   */
  function mountAddressForm(container, opts) {
    const o = opts || {};
    const init = o.initial || {};
    // Embedded mode renders a <div>: a <form> nested inside another form is dropped by the HTML parser.
    const tag = o.embedded ? 'div' : 'form';
    container.innerHTML =
      '<' + tag + ' class="form af"' + (o.embedded ? '' : ' novalidate') + '>' +
      '<div class="input-group"><input type="search" class="af-search" placeholder="Search village, town or landmark" aria-label="Search place">' +
      '<button type="button" class="btn btn-ghost" data-act="search">Search</button>' +
      '<button type="button" class="btn btn-gold" data-act="gps">📍 Use my location</button></div>' +
      '<div class="af-results small"></div>' +
      '<div class="loc-status af-coords"></div>' +
      '<div class="field"><label>Address line</label><input name="addressLine" type="text" maxlength="255" placeholder="Door no., street or farm landmark"></div>' +
      '<div class="field-row"><div class="field"><label>Village / Town</label><input name="village" type="text" maxlength="80"></div>' +
      '<div class="field"><label>Mandal / Taluk</label><input name="mandal" type="text" maxlength="80"></div>' +
      '<div class="field"><label class="req">District</label><input name="district" type="text" maxlength="80"></div>' +
      '<div class="field"><label class="req">State</label><input name="state" type="text" maxlength="80" autocomplete="address-level1"></div>' +
      '<div class="field"><label class="req">PIN code</label><input name="pinCode" type="text" inputmode="numeric" maxlength="6" autocomplete="postal-code" placeholder="6-digit PIN"></div>' +
      '<div class="field"><label>Label</label><input name="label" type="text" maxlength="50" placeholder="e.g. My farm, Shop, Home"></div></div>' +
      (o.showDefault ? '<label class="check"><input type="checkbox" name="makeDefault"> Make this my default location</label>' : '') +
      '<div class="alert error hidden af-err"></div>' +
      '<div class="btn-row"><button class="btn btn-primary" type="submit">' + esc(o.submitLabel || 'Save location') + '</button>' +
      (o.onCancel ? '<button class="btn btn-ghost" type="button" data-act="cancel">Cancel</button>' : '') + '</div></' + tag + '>';

    const form = $('.af', container);
    const errEl = $('.af-err', container);
    const resultsEl = $('.af-results', container);
    const coordsEl = $('.af-coords', container);
    const f = (name) => form.querySelector('[name="' + name + '"]');
    let lat = init.latitude != null ? Number(init.latitude) : null;
    let lon = init.longitude != null ? Number(init.longitude) : null;

    ['state', 'district', 'mandal', 'village', 'pinCode', 'label', 'addressLine'].forEach((k) => { if (init[k] != null) f(k).value = init[k]; });
    if (o.showDefault && init.defaultAddress) f('makeDefault').checked = true;

    const showErr = (m) => { errEl.textContent = m; errEl.classList.toggle('hidden', !m); };
    const updateCoords = () => {
      coordsEl.className = 'loc-status af-coords' + (lat != null ? ' ok' : '');
      coordsEl.textContent = lat != null
        ? '📍 Location captured (' + lat.toFixed(4) + ', ' + lon.toFixed(4) + '). Search or use your location again to change it.'
        : 'Search a place or tap "Use my location" to capture your location. It is optional, but lets buyers see how far you are.';
    };
    updateCoords();

    function placePin(la, lo) {
      lat = Math.round(la * 1e6) / 1e6; lon = Math.round(lo * 1e6) / 1e6;
      updateCoords();
    }

    function fillFrom(a) {
      const set = (name, v) => { if (v) f(name).value = v; };
      set('state', a.state);
      const district = (a.state_district || a.county || a.city || '').replace(/\s+district$/i, '');
      set('district', district);
      set('mandal', a.state_district && a.county ? a.county : (a.suburb || a.city_district || ''));
      set('village', a.village || a.town || a.hamlet || a.city || a.suburb || '');
      const pin = String(a.postcode || '').replace(/\s/g, '');
      if (/^\d{6}$/.test(pin)) f('pinCode').value = pin;
    }

    async function reverse() {
      try {
        const r = await nominatim('reverse', { lat, lon, zoom: 14 });
        if (r && r.address) fillFrom(r.address);
      } catch (e) { /* manual entry still works */ }
    }

    async function search() {
      const q = $('.af-search', container).value.trim();
      if (!q) return;
      resultsEl.textContent = 'Searching…';
      try {
        const rows = await nominatim('search', { q, countrycodes: 'in', limit: 5 });
        if (!rows.length) { resultsEl.textContent = 'No place found. Try a nearby town or add the district name.'; return; }
        resultsEl.innerHTML = rows.map((r, i) => '<div><button type="button" class="link-btn" data-pick="' + i + '">' + esc(r.display_name) + '</button></div>').join('');
        resultsEl.__rows = rows;
      } catch (e) { resultsEl.textContent = e.message + ' You can type the details manually.'; }
    }

    container.addEventListener('click', async (e) => {
      const pick = e.target.closest('[data-pick]');
      if (pick) {
        const r = resultsEl.__rows[Number(pick.dataset.pick)];
        placePin(Number(r.lat), Number(r.lon));
        if (r.address) fillFrom(r.address);
        resultsEl.textContent = '';
        return;
      }
      const btn = e.target.closest('[data-act]');
      if (!btn) return;
      if (btn.dataset.act === 'search') search();
      if (btn.dataset.act === 'cancel' && o.onCancel) o.onCancel();
      if (btn.dataset.act === 'gps') {
        btn.disabled = true;
        try {
          const p = await currentPosition();
          placePin(p.lat, p.lon);
          await reverse();
          showErr('');
        } catch (err) { showErr(err.message); } finally { btn.disabled = false; }
      }
    });
    $('.af-search', container).addEventListener('keydown', (e) => { if (e.key === 'Enter') { e.preventDefault(); search(); } });

    function collect() {
      const v = (n) => f(n).value.trim();
      return {
        label: v('label') || null, addressLine: v('addressLine') || null, state: v('state'), district: v('district'),
        mandal: v('mandal') || null, village: v('village') || null, pinCode: v('pinCode'),
        latitude: lat, longitude: lon, makeDefault: o.showDefault ? f('makeDefault').checked : false,
      };
    }
    function validate(d) {
      if (!d.state) return 'Please enter the state.';
      if (!d.district) return 'Please enter the district.';
      if (!/^\d{6}$/.test(d.pinCode)) return 'PIN code must be exactly 6 digits.';
      return '';
    }

    if (!o.embedded) form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const data = collect();
      const problem = validate(data);
      if (problem) { showErr(problem); return; }
      showErr('');
      const submit = $('button[type=submit]', form);
      submit.disabled = true;
      try { await o.onSubmit(data); } catch (err) { showErr(err.message || 'Could not save the location.'); } finally { submit.disabled = false; }
    });

    return { collect, validate, showError: showErr };
  }

  global.FSMap = { currentPosition, mountAddressForm };
})(window);
