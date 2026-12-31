(() => {
  'use strict';

  const STORAGE_KEYS = {
    circuits: 'pm4_circuits_v2',
    meta: 'pm4_sync_meta_v2',
    lang: 'pm4_is_bengali',
    dark: 'pm4_is_dark',
    remoteUrl: 'pm4_remote_url'
  };

  const DEFAULT_FEED = './motors.json';

  const state = {
    circuits: [],
    tab: 'circuits',
    searchQuery: '',
    searchOpen: false,
    sideFilter: 'All',
    starterFilter: 'All',
    expandedPanel: null,
    visibleCount: 40,
    isBootLoading: false,
    isBengali: localStorage.getItem(STORAGE_KEYS.lang) === 'true',
    isDark: localStorage.getItem(STORAGE_KEYS.dark) === 'true',
    syncStatus: 'idle',
    syncMessage: '',
    lastSyncAt: null,
    remoteUrl: localStorage.getItem(STORAGE_KEYS.remoteUrl) || DEFAULT_FEED
  };

  const t = (en, bn) => (state.isBengali ? bn : en);

  function esc(val) {
    return String(val ?? '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function circuitKey(c) {
    return `${String(c.circuitId || '').trim().toLowerCase()}|${String(c.panelNo || '').trim().toLowerCase()}`;
  }

  function starterClass(type) {
    const l = String(type || '').trim().toLowerCase();
    if (l === 'vfd') return 'vfd';
    if (l.includes('star')) return 'star-delta';
    if (l === 'dol') return 'dol';
    if (l.includes('soft')) return 'soft';
    if (l.includes('reverse') || l.includes('forward')) return 'rev';
    return '';
  }

  function normalizeStarter(raw) {
    const s = String(raw || '').trim();
    const l = s.toLowerCase();
    if (l.includes('soft')) return 'Soft Starter';
    if (l.includes('star')) return 'Star-Delta';
    if (l.includes('reverse') || l.includes('forward')) return 'Reverse/Forward';
    if (l.includes('dol')) return 'DOL';
    if (l.includes('vfd')) return 'VFD';
    return s;
  }

  function starterFullLabel(type) {
    const l = String(type || '').trim().toLowerCase();
    if (l === 'vfd') return t('VFD (Variable Frequency Drive)', 'VFD (ভ্যারিয়েবল ফ্রিকোয়েন্সি ড্রাইভ)');
    if (l.includes('star')) return t('Star-Delta Starter', 'Star-Delta (স্টার-ডেল্টা স্টার্টার)');
    if (l === 'dol') return t('DOL (Direct On Line)', 'DOL (সরাসরি সংযোগ)');
    if (l.includes('soft')) return t('Soft Starter', 'Soft Starter (সফট স্টার্টার)');
    if (l.includes('reverse') || l.includes('forward')) return t('Reverse/Forward Starter', 'Reverse/Forward (রিভার্স/ফরওয়ার্ড)');
    return type || '—';
  }

  let toastTimer = null;
  function showToast(msg) {
    const el = document.getElementById('toast');
    el.textContent = msg;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.add('hidden'), 2400);
  }

  function loadLocalData() {
    try {
      const raw = localStorage.getItem(STORAGE_KEYS.circuits);
      state.circuits = raw ? JSON.parse(raw) : [];
      const metaRaw = localStorage.getItem(STORAGE_KEYS.meta);
      if (metaRaw) {
        const meta = JSON.parse(metaRaw);
        state.lastSyncAt = meta.lastSyncAt || null;
      }
    } catch {
      state.circuits = [];
    }
  }

  function saveLocalData() {
    localStorage.setItem(STORAGE_KEYS.circuits, JSON.stringify(state.circuits));
  }

  function saveMeta() {
    localStorage.setItem(STORAGE_KEYS.meta, JSON.stringify({ lastSyncAt: state.lastSyncAt }));
  }

  function mergeRemoteCircuits(remoteList) {
    const byKey = new Map(state.circuits.map((c) => [circuitKey(c), c]));
    let added = 0;
    let updated = 0;

    remoteList.forEach((r, idx) => {
      if (!r || (!r.circuitId && !r.panelNo && !r.motorDescription)) return;
      const clean = {
        slNo: Number.isFinite(Number(r.slNo)) ? Number(r.slNo) : idx + 1,
        panelNo: String(r.panelNo || 'General').trim(),
        panelSide: String(r.panelSide || 'Front Side').toLowerCase().includes('back') ? 'Back Side' : 'Front Side',
        circuitId: String(r.circuitId || `MTR-${idx + 1}`).trim(),
        motorDescription: String(r.motorDescription || '').trim(),
        powerRating: String(r.powerRating || '').trim(),
        ratedCurrent: String(r.ratedCurrent || '').trim(),
        voltage: String(r.voltage || '').trim(),
        rpm: String(r.rpm || '').trim(),
        starterType: normalizeStarter(r.starterType),
        locationArea: String(r.locationArea || '').trim(),
        remarks: String(r.remarks || '').trim()
      };
      const k = circuitKey(clean);
      const local = byKey.get(k);
      if (!local) {
        byKey.set(k, { ...clean, userNotes: '', isFavorite: false });
        added++;
      } else {
        const changed = ['slNo', 'panelSide', 'motorDescription', 'powerRating', 'ratedCurrent', 'voltage', 'rpm', 'starterType', 'locationArea', 'remarks']
          .some((f) => String(local[f] ?? '') !== String(clean[f] ?? ''));
        if (changed) {
          byKey.set(k, {
            ...clean,
            // Preserve user's personal notes & bookmarks across all updates!
            userNotes: local.userNotes || '',
            isFavorite: Boolean(local.isFavorite)
          });
          updated++;
        }
      }
    });

    state.circuits = Array.from(byKey.values());
    saveLocalData();
    return { added, updated };
  }

  async function fetchWithTimeout(url, options = {}, timeoutMs = 6000) {
    const controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
    const timer = controller ? setTimeout(() => controller.abort(), timeoutMs) : null;
    try {
      return await fetch(url, controller ? { ...options, signal: controller.signal } : options);
    } finally {
      if (timer) clearTimeout(timer);
    }
  }

  async function syncFromFeed(force = false) {
    if (!navigator.onLine && state.circuits.length > 0 && state.remoteUrl !== DEFAULT_FEED) {
      state.syncStatus = 'offline';
      state.syncMessage = t('Offline mode — showing saved data', 'অফলাইন মোড — সংরক্ষিত ডেটা দেখাচ্ছে');
      updateChromeText();
      return;
    }

    state.syncStatus = 'syncing';
    state.syncMessage = t('Checking for updates...', 'আপডেট যাচাই করা হচ্ছে...');
    updateChromeText();

    try {
      const target = state.remoteUrl || DEFAULT_FEED;
      const cacheBuster = force ? `${target.includes('?') ? '&' : '?'}t=${Date.now()}` : '';
      const res = await fetchWithTimeout(target + cacheBuster, { cache: force ? 'no-store' : 'default' }, 6500);
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const json = await res.json();
      const list = Array.isArray(json) ? json : (json.circuits || []);
      const hadCircuits = state.circuits.length > 0;
      const { added, updated } = mergeRemoteCircuits(list);
      state.isBootLoading = false;
      state.lastSyncAt = new Date().toISOString();
      saveMeta();
      state.syncStatus = 'updated';
      state.syncMessage = (added || updated)
        ? t(`Synced: ${updated} updated, ${added} added`, `সিঙ্ক হয়েছে: ${updated}টি আপডেট, ${added}টি নতুন`)
        : t(`Up to date (${list.length} circuits)`, `সব তথ্য হালনাগাদ (${list.length}টি)`);
      if (force) showToast(state.syncMessage);
      // Avoid unnecessary full DOM thrash if nothing actually changed and UI already painted
      if (!hadCircuits || added || updated) {
        render();
      } else {
        updateChromeText();
      }
      return;
    } catch (err) {
      state.isBootLoading = false;
      state.syncStatus = navigator.onLine ? 'error' : 'offline';
      state.syncMessage = navigator.onLine
        ? t(`Sync delayed (${err.name === 'AbortError' ? 'slow network' : err.message})`, 'নেটওয়ার্ক ধীর — সংরক্ষিত ডেটা চালু আছে')
        : t('Offline — using saved circuits', 'অফলাইন — সংরক্ষিত তথ্য চালু আছে');
      if (force) showToast(state.syncMessage);
    }

    if (state.circuits.length === 0) render();
    else updateChromeText();
  }

  function applyTheme() {
    document.body.setAttribute('data-theme', state.isDark ? 'dark' : 'light');
    const meta = document.getElementById('theme-color-meta');
    if (meta) meta.setAttribute('content', state.isDark ? '#0B1120' : '#0284C7');
  }

  function updateChromeText() {
    document.getElementById('app-title').textContent = t('PM-4 Motor Tracker', 'পিএম-৪ মোটর ট্র্যাকার');
    document.getElementById('app-subtitle').textContent = t('Electrical Control Room Register', 'ইলেকট্রিক্যাল কন্ট্রোল রুম');
    document.getElementById('drawer-title').textContent = t('PM-4 Motor Tracker', 'পিএম-৪ মোটর ট্র্যাকার');
    document.getElementById('drawer-subtitle').textContent = t('Electrical Control Room • v2.0', 'ইলেকট্রিক্যাল কন্ট্রোল রুম • v2.0');
    document.getElementById('menu-sync-title').textContent = t('Auto-Sync & Data Update', 'অটো-সিঙ্ক ও ডেটা আপডেট');
    document.getElementById('menu-sync-subtitle').textContent = state.syncMessage || t('Up to date', 'হালনাগাদ আছে');
    document.getElementById('menu-lang-label').textContent = t('Language', 'ভাষা (Language)');
    document.getElementById('menu-theme-label').textContent = t('Theme', 'থিম (Theme)');
    document.getElementById('theme-light-btn').textContent = t('Light', 'লাইট মোড');
    document.getElementById('theme-dark-btn').textContent = t('Dark', 'ডার্ক মোড');
    document.getElementById('drawer-count-label').textContent = t(`Total circuits stored: ${state.circuits.length}`, `মোট সংরক্ষিত সার্কিট: ${state.circuits.length} টি`);
    document.getElementById('nav-circuits').textContent = t('Circuits', 'সার্কিট');
    document.getElementById('nav-panels').textContent = t('Panels', 'প্যানেলসমূহ');
    document.getElementById('nav-saved').textContent = t('Saved', 'সংরক্ষিত');
    document.getElementById('nav-stats').textContent = t('Stats', 'পরিসংখ্যান');
    document.getElementById('search-input').placeholder = t('Search ID, Panel, Name...', 'মোটর / প্যানেল খুঁজুন...');

    document.getElementById('lang-en-btn').classList.toggle('active', !state.isBengali);
    document.getElementById('lang-bn-btn').classList.toggle('active', state.isBengali);
    document.getElementById('theme-light-btn').classList.toggle('active', !state.isDark);
    document.getElementById('theme-dark-btn').classList.toggle('active', state.isDark);

    const favCount = state.circuits.filter((c) => c.isFavorite).length;
    const savedBadge = document.getElementById('saved-badge');
    savedBadge.textContent = favCount;
    savedBadge.classList.toggle('hidden', favCount === 0);

    const dot = document.getElementById('menu-status-dot');
    dot.classList.toggle('hidden', !(state.syncStatus === 'syncing' || state.syncStatus === 'error'));
    dot.classList.toggle('error', state.syncStatus === 'error');

    const fabStack = document.getElementById('fab-stack');
    fabStack.classList.toggle('hidden', state.tab !== 'circuits' && state.tab !== 'panels');

    const searchOverlay = document.getElementById('search-overlay');
    const searchBtn = document.getElementById('fab-search-btn');
    const searchDot = document.getElementById('search-active-dot');
    const clearBtn = document.getElementById('clear-search-btn');
    if (searchOverlay) searchOverlay.classList.toggle('hidden', !state.searchOpen);
    searchBtn.classList.toggle('active', state.searchOpen || Boolean(state.searchQuery.trim()));
    searchDot.classList.toggle('hidden', !state.searchQuery.trim());
    clearBtn.classList.toggle('hidden', !state.searchQuery);

    document.querySelectorAll('.nav-item').forEach((btn) => {
      btn.classList.toggle('active', btn.dataset.tab === state.tab);
    });
  }

  const BN_DIGITS = { '০':'0','১':'1','২':'2','৩':'3','৪':'4','৫':'5','৬':'6','৭':'7','৮':'8','৯':'9' };

  function normalizeDigits(val) {
    return String(val || '').replace(/[০-৯]/g, (d) => BN_DIGITS[d] || d);
  }

  function compactText(val) {
    return normalizeDigits(val).toLowerCase().replace(/[^a-z0-9]/g, '');
  }

  function matchScore(c, rawQ, cmpQ) {
    if (!rawQ) return 0;
    const cid = String(c.circuitId || '').toLowerCase();
    const cidCmp = compactText(cid);
    const panel = String(c.panelNo || '').toLowerCase();
    const panelCmp = compactText(panel);
    if (cid === rawQ || (cmpQ && cidCmp === cmpQ)) return 0;
    if (cid.startsWith(rawQ) || (cmpQ && cidCmp.startsWith(cmpQ))) return 1;
    if (cid.includes(rawQ) || (cmpQ && cidCmp.includes(cmpQ))) return 2;
    if (panel === rawQ || (cmpQ && panelCmp === cmpQ)) return 3;
    if (panel.startsWith(rawQ) || (cmpQ && panelCmp.startsWith(cmpQ))) return 4;
    if (panel.includes(rawQ) || (cmpQ && panelCmp.includes(cmpQ))) return 5;
    const fields = [
      c.motorDescription, c.powerRating, c.ratedCurrent,
      c.voltage, c.rpm, c.starterType, c.panelSide, c.locationArea, c.userNotes
    ];
    if (fields.some((v) => String(v || '').toLowerCase().includes(rawQ))) return 6;
    if (cmpQ && fields.some((v) => compactText(v).includes(cmpQ))) return 7;
    return -1;
  }

  function getFilteredCircuits(ignoreSideStarter = false) {
    const rawQ = normalizeDigits(state.searchQuery).trim().toLowerCase();
    const cmpQ = compactText(rawQ);
    const matched = [];
    for (const c of state.circuits) {
      if (!ignoreSideStarter) {
        if (state.sideFilter !== 'All' && c.panelSide !== state.sideFilter) continue;
        if (state.starterFilter !== 'All' && String(c.starterType).toLowerCase() !== state.starterFilter.toLowerCase()) continue;
      }
      const score = matchScore(c, rawQ, cmpQ);
      if (score >= 0) matched.push({ c, score });
    }
    if (rawQ) {
      matched.sort((a, b) => a.score - b.score || String(a.c.circuitId).localeCompare(String(b.c.circuitId)));
    }
    return matched.map((x) => x.c);
  }

  function scrollMainToTop() {
    const root = document.getElementById('main-content');
    if (root) root.scrollTop = 0;
  }

  function renderQuickSearchResults() {
    const listEl = document.getElementById('search-results-list');
    const metaEl = document.getElementById('search-panel-meta');
    const countEl = document.getElementById('search-result-count');
    const applyBtn = document.getElementById('search-apply-btn');
    if (!listEl || !metaEl) return;

    const rawQ = state.searchQuery.trim();
    if (!rawQ) {
      metaEl.classList.add('hidden');
      const sample = state.circuits.slice(0, 3);
      listEl.innerHTML = `
        <div class="search-hint-box">
          <strong>${t('Type Motor ID, Panel No., or Name', 'মোটর নাম্বার, প্যানেল বা নাম লিখুন')}</strong>
          <span>${t('Example: 362, P362M, Q-15, VFD', 'উদাহরণ: ৩৬২, 362, P362M, Q-15')}</span>
        </div>
        ${sample.map((c) => quickResultHtml(c)).join('')}
      `;
      bindQuickResultClicks(listEl);
      return;
    }

    const matches = getFilteredCircuits(true);
    metaEl.classList.remove('hidden');
    countEl.textContent = `${matches.length} ${t('circuits found', 'টি সার্কিট পাওয়া গেছে')}`;
    applyBtn.textContent = t('Show in list', 'তালিকায় দেখুন');
    applyBtn.classList.toggle('hidden', matches.length === 0);

    if (!matches.length) {
      listEl.innerHTML = `
        <div class="search-hint-box">
          <strong>${t('No matching circuit found', 'কোনো সার্কিট পাওয়া যায়নি')}</strong>
          <span>${t('Check the motor number or try panel number.', 'মোটর নাম্বার যাচাই করুন অথবা প্যানেল নম্বর লিখুন।')}</span>
        </div>
      `;
      return;
    }

    const displayLimit = 40;
    const shown = matches.slice(0, displayLimit);
    listEl.innerHTML = shown.map((c, idx) => quickResultHtml(c, idx === 0)).join('') +
      (matches.length > displayLimit
        ? `<div class="search-hint-box" style="padding:10px;">${t(`Showing top ${displayLimit} of ${matches.length} — tap "Show in list" to view all`, `মোট ${matches.length}টির মধ্যে প্রথম ${displayLimit}টি দেখানো হচ্ছে`)}</div>`
        : '');
    listEl.scrollTop = 0;
    bindQuickResultClicks(listEl);
  }

  function quickResultHtml(c, isBest = false) {
    const isFront = c.panelSide === 'Front Side';
    const sCls = starterClass(c.starterType);
    return `
      <button type="button" class="search-result-item ${isBest ? 'best-match' : ''}" data-qkey="${esc(circuitKey(c))}">
        ${isBest ? `<span class="search-best-tag">${t('★ BEST MATCH', '★ প্রথম রেজাল্ট')}</span>` : ''}
        <div class="search-result-top">
          <span class="search-result-id">${esc(c.circuitId)}</span>
          <div class="card-badges">
            <span class="badge">${esc(c.panelNo)}</span>
            <span class="badge ${isFront ? 'front' : 'back'}">${esc(state.isBengali ? (isFront ? 'সামনের দিক' : 'পেছনের দিক') : c.panelSide)}</span>
          </div>
        </div>
        <div class="search-result-desc">${esc(c.motorDescription || t('Motor Description Unavailable', 'মোটরের বিবরণ নেই'))}</div>
        <div class="search-result-specs">
          ${c.powerRating ? `<span class="badge">⚡ ${esc(c.powerRating)}</span>` : ''}
          ${c.ratedCurrent ? `<span class="badge">${esc(c.ratedCurrent)}</span>` : ''}
          ${c.starterType ? `<span class="badge ${sCls}">${esc(c.starterType)}</span>` : ''}
        </div>
      </button>
    `;
  }

  function bindQuickResultClicks(container) {
    container.querySelectorAll('[data-qkey]').forEach((btn) => {
      btn.onclick = () => {
        const target = state.circuits.find((c) => circuitKey(c) === btn.dataset.qkey);
        if (target) {
          closeSearchPopup();
          state.visibleCount = 40;
          render();
          scrollMainToTop();
          openDetailModal(target);
        }
      };
    });
  }

  function openSearchPopup() {
    state.searchOpen = true;
    syncVisualViewport();
    const input = document.getElementById('search-input');
    if (input) input.value = state.searchQuery;
    updateChromeText();
    renderQuickSearchResults();
    if (input) {
      setTimeout(() => {
        input.focus({ preventScroll: true });
        syncVisualViewport();
      }, 40);
      setTimeout(syncVisualViewport, 180);
      setTimeout(syncVisualViewport, 360);
    }
  }

  function closeSearchPopup() {
    state.searchOpen = false;
    const input = document.getElementById('search-input');
    if (input) input.blur();
    updateChromeText();
  }

  function syncVisualViewport() {
    const vv = window.visualViewport;
    if (vv) {
      document.documentElement.style.setProperty('--vv-top', `${Math.max(0, vv.offsetTop)}px`);
      document.documentElement.style.setProperty('--vv-height', `${vv.height}px`);
    } else {
      document.documentElement.style.removeProperty('--vv-top');
      document.documentElement.style.removeProperty('--vv-height');
    }
  }

  function cardHtml(c) {
    const isFront = c.panelSide === 'Front Side';
    const key = esc(circuitKey(c));
    const sCls = starterClass(c.starterType);
    return `
      <article class="motor-card" data-key="${key}">
        <div class="card-top">
          <button class="circuit-id-chip" data-copy="${esc(c.circuitId)}" type="button">${esc(c.circuitId)}</button>
          <div class="card-badges">
            <span class="badge">${esc(c.panelNo)}</span>
            <span class="badge ${isFront ? 'front' : 'back'}">${esc(state.isBengali ? (isFront ? 'সামনের দিক' : 'পেছনের দিক') : c.panelSide)}</span>
            <button class="fav-btn ${c.isFavorite ? 'active' : ''}" data-fav="${key}" type="button" aria-label="Bookmark">
              <svg viewBox="0 0 24 24" class="icon">${c.isFavorite
                ? '<path d="M17 3H7c-1.1 0-2 .9-2 2v16l7-3 7 3V5c0-1.1-.9-2-2-2z"/>'
                : '<path d="M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2zm0 15l-5-2.18L7 18V5h10v13z"/>'}</svg>
            </button>
          </div>
        </div>
        <p class="card-desc">${esc(c.motorDescription || t('Motor Description Unavailable', 'মোটরের বিবরণ নেই'))}</p>
        ${c.locationArea ? `<p class="card-meta">${t('Area', 'লোকেশন')}: ${esc(c.locationArea)}</p>` : ''}
        <div class="specs-row">
          ${c.powerRating ? `<span class="badge">⚡ ${esc(c.powerRating)}</span>` : ''}
          ${c.voltage ? `<span class="badge">${esc(c.voltage)}</span>` : ''}
          ${c.ratedCurrent ? `<span class="badge">${esc(c.ratedCurrent)}</span>` : ''}
          ${c.rpm ? `<span class="badge">${esc(c.rpm)}</span>` : ''}
          ${c.starterType ? `<span class="badge ${sCls}">${esc(c.starterType)}</span>` : ''}
          ${c.userNotes ? `<span class="badge">📝 ${t('Notes', 'নোট')}</span>` : ''}
        </div>
      </article>
    `;
  }

  function renderCircuitsTab(root) {
    const list = getFilteredCircuits();
    const hasFilter = state.searchQuery.trim() || state.sideFilter !== 'All' || state.starterFilter !== 'All';
    const starters = ['VFD', 'Star-Delta', 'DOL', 'Soft Starter', 'Reverse/Forward'];
    const shown = list.slice(0, state.visibleCount);
    const remaining = list.length - shown.length;

    root.innerHTML = `
      <div class="chip-row">
        <button class="chip ${!hasFilter ? 'active' : ''}" data-reset="1" type="button">${t('All Circuits', 'সকল সার্কিট')}</button>
        <button class="chip front ${state.sideFilter === 'Front Side' ? 'active' : ''}" data-side="Front Side" type="button">${t('Front Side', 'সামনের দিক')}</button>
        <button class="chip back ${state.sideFilter === 'Back Side' ? 'active' : ''}" data-side="Back Side" type="button">${t('Back Side', 'পেছনের দিক')}</button>
        ${starters.map((s) => `<button class="chip ${s === 'Reverse/Forward' ? 'rev' : ''} ${state.starterFilter === s ? 'active' : ''}" data-starter="${s}" type="button">${s}</button>`).join('')}
        ${hasFilter ? `<button class="chip" data-reset="1" type="button">${t('Reset ✕', 'রিসেট ✕')}</button>` : ''}
      </div>
      <div class="count-bar">
        <span>${state.isBootLoading ? t('Loading circuits...', 'সার্কিট লোড হচ্ছে...') : `${list.length} ${t('circuits found', 'টি সার্কিট পাওয়া গেছে')}`}</span>
        ${state.searchQuery.trim() ? `<button class="query-pill" data-clear-query="1" type="button">"${esc(state.searchQuery)}" ✕</button>` : ''}
      </div>
      ${state.isBootLoading && !list.length
        ? `<div class="empty-state"><h3>${t('Loading motor circuits...', 'মোটর সার্কিট লোড হচ্ছে...')}</h3><p>${t('Preparing offline copy for instant use.', 'দ্রুত চালুর জন্য অফলাইন কপি তৈরি হচ্ছে।')}</p></div>`
        : list.length
          ? `<div class="list-wrap">${shown.map(cardHtml).join('')}${remaining > 0 ? `<button id="load-more-btn" class="btn btn-soft" type="button" style="width:100%;margin-top:4px;">${t(`Show more circuits (${remaining} left)`, `আরও সার্কিট দেখুন (${remaining}টি বাকি)`)}</button>` : ''}</div>`
          : `<div class="empty-state"><h3>${t('No matching circuits found', 'কোন সার্কিট পাওয়া যায়নি')}</h3><p>${t('Try another ID, panel, or clear filters.', 'অন্য আইডি/প্যানেল দিয়ে খুঁজুন বা ফিল্টার রিসেট করুন।')}</p></div>`}
    `;

    const loadMoreBtn = document.getElementById('load-more-btn');
    if (loadMoreBtn) {
      loadMoreBtn.onclick = () => {
        const keepScroll = root.scrollTop;
        state.visibleCount += 60;
        renderCircuitsTab(root);
        root.scrollTop = keepScroll;
      };
    }

    root.querySelectorAll('[data-side]').forEach((b) => b.onclick = () => {
      state.sideFilter = state.sideFilter === b.dataset.side ? 'All' : b.dataset.side;
      state.visibleCount = 40;
      render();
      scrollMainToTop();
    });
    root.querySelectorAll('[data-starter]').forEach((b) => b.onclick = () => {
      state.starterFilter = state.starterFilter === b.dataset.starter ? 'All' : b.dataset.starter;
      state.visibleCount = 40;
      render();
      scrollMainToTop();
    });
    root.querySelectorAll('[data-reset]').forEach((b) => b.onclick = () => {
      state.searchQuery = '';
      state.sideFilter = 'All';
      state.starterFilter = 'All';
      state.visibleCount = 40;
      document.getElementById('search-input').value = '';
      render();
      scrollMainToTop();
    });
    const cq = root.querySelector('[data-clear-query]');
    if (cq) cq.onclick = () => {
      state.searchQuery = '';
      state.visibleCount = 40;
      document.getElementById('search-input').value = '';
      render();
      scrollMainToTop();
    };
    bindCardEvents(root);
  }

  function renderPanelsTab(root) {
    const rawQ = normalizeDigits(state.searchQuery).trim().toLowerCase();
    const cmpQ = compactText(rawQ);
    const filtered = state.circuits.filter((c) => !rawQ || matchScore(c, rawQ, cmpQ) >= 0);
    const map = new Map();
    filtered.forEach((c) => {
      if (!map.has(c.panelNo)) map.set(c.panelNo, []);
      map.get(c.panelNo).push(c);
    });
    const panels = Array.from(map.entries()).sort((a, b) => a[0].localeCompare(b[0]));
    const autoExpandAll = Boolean(rawQ) && panels.length <= 3;

    root.innerHTML = `
      <div class="count-bar" style="padding-top:12px;">
        <span>${t(`Control Room Panels (${panels.length})`, `কন্ট্রোল রুমের প্যানেলসমূহ (${panels.length} টি)`)}</span>
        <span>${rawQ ? `<button class="query-pill" data-clear-panel-q="1" type="button">"${esc(state.searchQuery)}" ✕</button>` : t('Tap panel to open', 'দেখতে প্যানেলে ট্যাপ করুন')}</span>
      </div>
      <div class="list-wrap">
        ${panels.map(([panelNo, items]) => {
          const front = items.filter((i) => i.panelSide === 'Front Side');
          const back = items.filter((i) => i.panelSide === 'Back Side');
          const open = autoExpandAll || state.expandedPanel === panelNo;
          return `
            <div class="panel-card">
              <div class="panel-header" data-panel="${esc(panelNo)}">
                <div class="panel-header-left">
                  <div>
                    <h3 class="panel-title">${esc(panelNo)}</h3>
                    <p class="panel-sub">${t('Total Circuits', 'মোট সার্কিট')}: ${items.length}</p>
                  </div>
                </div>
                <div class="card-badges">
                  ${front.length ? `<span class="badge front">${t('Front', 'সামনে')} ${front.length}</span>` : ''}
                  ${back.length ? `<span class="badge back">${t('Back', 'পেছনে')} ${back.length}</span>` : ''}
                  <span style="font-weight:800;margin-left:4px;">${open ? '▾' : '▸'}</span>
                </div>
              </div>
              ${open ? `<div class="panel-body">${items.map(cardHtml).join('')}</div>` : ''}
            </div>
          `;
        }).join('')}
      </div>
    `;

    const cpq = root.querySelector('[data-clear-panel-q]');
    if (cpq) cpq.onclick = () => {
      state.searchQuery = '';
      document.getElementById('search-input').value = '';
      render();
      scrollMainToTop();
    };
    root.querySelectorAll('[data-panel]').forEach((h) => h.onclick = () => {
      state.expandedPanel = state.expandedPanel === h.dataset.panel ? null : h.dataset.panel;
      render();
    });
    bindCardEvents(root);
  }

  function renderSavedTab(root) {
    const favs = state.circuits.filter((c) => c.isFavorite);
    root.innerHTML = `
      <div class="info-banner">
        <strong>${t('Pinned & Bookmarked Circuits', 'সংরক্ষিত ও পিন করা সার্কিট')}</strong>
        ${t('Pin circuits for quick shift access or maintenance checks.', 'দ্রুত পাওয়ার জন্য সার্কিটের বুকমার্ক আইকনে ট্যাপ করুন।')}
      </div>
      ${favs.length
        ? `<div class="list-wrap">${favs.map(cardHtml).join('')}</div>`
        : `<div class="empty-state"><h3>${t('No pinned circuits', 'কোন সংরক্ষিত সার্কিট নেই')}</h3><p>${t('Tap the bookmark icon on any motor card.', 'যেকোনো মোটর কার্ডের বুকমার্ক আইকনে চাপ দিন।')}</p></div>`}
    `;
    bindCardEvents(root);
  }

  function renderStatsTab(root) {
    const total = state.circuits.length;
    const panels = new Set(state.circuits.map((c) => c.panelNo)).size;
    const front = state.circuits.filter((c) => c.panelSide === 'Front Side').length;
    const back = state.circuits.filter((c) => c.panelSide === 'Back Side').length;

    const groups = [
      { key: 'VFD', label: 'VFD (Variable Frequency Drive)', color: 'var(--vfd)' },
      { key: 'Star-Delta', label: 'Star-Delta', color: 'var(--star-delta)' },
      { key: 'DOL', label: 'DOL (Direct-On-Line)', color: 'var(--dol)' },
      { key: 'Soft Starter', label: 'Soft Starter', color: 'var(--soft)' },
      { key: 'Reverse/Forward', label: 'Reverse/Forward', color: 'var(--rev)' }
    ];

    root.innerHTML = `
      <div class="stats-hero">
        <h2>${t('PM-4 Electrical Control Room', 'পিএম-৪ ইলেকট্রিক্যাল কন্ট্রোল রুম')}</h2>
        <p>${t('Motor Circuit Tracking Register • Auto-Updating App', 'মোটর সার্কিট ট্র্যাকিং রেজিস্টার • অটো-আপডেট অ্যাপ')}</p>
      </div>
      <div class="stats-grid">
        <div class="stat-box"><span>${t('Total Circuits', 'মোট সার্কিট')}</span><strong>${total}</strong><small>${t('Saved offline', 'অফলাইনে সংরক্ষিত')}</small></div>
        <div class="stat-box"><span>${t('Total Panels', 'মোট প্যানেল')}</span><strong>${panels}</strong><small>Panel-01 to HB08</small></div>
        <div class="stat-box"><span>${t('Front Side', 'সামনের দিক')}</span><strong style="color:var(--front)">${front}</strong><small>${total ? Math.round((front * 100) / total) : 0}%</small></div>
        <div class="stat-box"><span>${t('Back Side', 'পেছনের দিক')}</span><strong style="color:var(--back)">${back}</strong><small>${total ? Math.round((back * 100) / total) : 0}%</small></div>
      </div>
      <div class="dist-card">
        <h3>${t('Starter Types (Tap to filter)', 'স্টার্টার টাইপ (ট্যাপ করে ফিল্টার করুন)')}</h3>
        ${groups.map((g) => {
          const count = state.circuits.filter((c) => c.starterType === g.key).length;
          const pct = total ? Math.round((count * 100) / total) : 0;
          return `
            <div class="dist-row" data-filter-starter="${g.key}">
              <div class="dist-row-head"><span>${g.label}</span><span style="color:${g.color}">${count} (${pct}%)</span></div>
              <div class="bar-track"><div class="bar-fill" style="width:${pct}%;background:${g.color}"></div></div>
            </div>
          `;
        }).join('')}
      </div>
    `;

    root.querySelectorAll('[data-filter-starter]').forEach((row) => row.onclick = () => {
      state.starterFilter = row.dataset.filterStarter;
      state.tab = 'circuits';
      render();
    });
  }

  function bindCardEvents(root) {
    root.querySelectorAll('[data-copy]').forEach((btn) => btn.onclick = (e) => {
      e.stopPropagation();
      navigator.clipboard?.writeText(btn.dataset.copy).catch(() => {});
      showToast(t('Circuit ID copied', 'সার্কিট আইডি কপি হয়েছে'));
    });

    root.querySelectorAll('[data-fav]').forEach((btn) => btn.onclick = (e) => {
      e.stopPropagation();
      const target = state.circuits.find((c) => circuitKey(c) === btn.dataset.fav);
      if (target) {
        target.isFavorite = !target.isFavorite;
        saveLocalData();
        render();
      }
    });

    root.querySelectorAll('.motor-card').forEach((card) => card.onclick = () => {
      const target = state.circuits.find((c) => circuitKey(c) === card.dataset.key);
      if (target) openDetailModal(target);
    });
  }

  function openModal(html) {
    const sheet = document.getElementById('modal-sheet');
    sheet.innerHTML = `<div class="sheet-handle"></div>${html}`;
    sheet.classList.remove('hidden');
    document.getElementById('modal-backdrop').classList.remove('hidden');
  }

  function closeModal() {
    document.getElementById('modal-sheet').classList.add('hidden');
    document.getElementById('modal-backdrop').classList.add('hidden');
  }

  function openDetailModal(c) {
    const isFront = c.panelSide === 'Front Side';
    const summary = [
      `PM-4 Motor Circuit: ${c.circuitId}`,
      `Panel: ${c.panelNo} (${c.panelSide})`,
      `Description: ${c.motorDescription || '—'}`,
      c.powerRating ? `Power: ${c.powerRating}` : '',
      c.ratedCurrent ? `Rated Current: ${c.ratedCurrent}` : '',
      c.voltage ? `Voltage: ${c.voltage}` : '',
      c.rpm ? `RPM: ${c.rpm}` : '',
      c.starterType ? `Starter: ${c.starterType}` : '',
      c.locationArea ? `Location: ${c.locationArea}` : '',
      c.remarks ? `Remarks: ${c.remarks}` : '',
      c.userNotes ? `Notes: ${c.userNotes}` : ''
    ].filter(Boolean).join('\n');

    openModal(`
      <div class="sheet-header">
        <div>
          <small style="color:var(--text-muted)">${t('Motor Circuit Details', 'মোটর সার্কিট বিবরণ')}</small>
          <h2>${esc(c.circuitId)}</h2>
        </div>
        <div class="sheet-actions">
          <button id="m-fav" class="icon-btn" type="button" aria-label="Bookmark" style="color:${c.isFavorite ? 'var(--primary)' : 'var(--text-muted)'}">
            <svg viewBox="0 0 24 24" class="icon">${c.isFavorite ? '<path d="M17 3H7c-1.1 0-2 .9-2 2v16l7-3 7 3V5c0-1.1-.9-2-2-2z"/>' : '<path d="M17 3H7c-1.1 0-1.99.9-1.99 2L5 21l7-3 7 3V5c0-1.1-.9-2-2-2zm0 15l-5-2.18L7 18V5h10v13z"/>'}</svg>
          </button>
          <button id="m-copy" class="icon-btn" type="button" aria-label="Copy">
            <svg viewBox="0 0 24 24" class="icon"><path d="M16 1H4c-1.1 0-2 .9-2 2v14h2V3h12V1zm3 4H8c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h11c1.1 0 2-.9 2-2V7c0-1.1-.9-2-2-2zm0 16H8V7h11v14z"/></svg>
          </button>
          <button id="m-close" class="icon-btn" type="button" aria-label="Close">
            <svg viewBox="0 0 24 24" class="icon"><path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>
          </button>
        </div>
      </div>

      <div class="cabinet-card">
        <p class="cabinet-title">${t('Control Cabinet Position', 'প্যানেল ক্যাবিনেট অবস্থান')}</p>
        <div class="cabinet-grid">
          <div class="cabinet-box ${isFront ? 'active-front' : ''}">
            <span>${t('FRONT SIDE', 'সামনের দিক')}</span>
            ${isFront ? '<span class="cabinet-dot"></span>' : ''}
          </div>
          <div class="cabinet-box ${!isFront ? 'active-back' : ''}">
            <span>${t('BACK SIDE', 'পেছনের দিক')}</span>
            ${!isFront ? '<span class="cabinet-dot"></span>' : ''}
          </div>
        </div>
        <div class="cabinet-footer">
          <span class="cabinet-panel-label">${t('Panel:', 'প্যানেল:')} ${esc(c.panelNo)}</span>
          <span class="cabinet-side-pill ${isFront ? 'front' : 'back'}">${esc(state.isBengali ? (isFront ? 'সামনের দিক (Front)' : 'পেছনের দিক (Back)') : c.panelSide)}</span>
        </div>
      </div>

      <h3 class="section-label">${t('Technical Specifications', 'টেকনিক্যাল স্পেসিফিকেশন')}</h3>
      <div class="detail-row"><span>${t('Motor Description', 'মোটরের নাম ও বিবরণ')}</span><strong>${esc(c.motorDescription || '—')}</strong></div>
      <div class="detail-row"><span>${t('Power Rating', 'পাওয়ার রেটিং')}</span><strong>${esc(c.powerRating || '—')}</strong></div>
      ${c.ratedCurrent ? `<div class="detail-row"><span>${t('Rated Current', 'রেটেড কারেন্ট')}</span><strong>${esc(c.ratedCurrent)}</strong></div>` : ''}
      ${c.voltage ? `<div class="detail-row"><span>${t('Voltage', 'ভোল্টেজ')}</span><strong>${esc(c.voltage)}</strong></div>` : ''}
      ${c.rpm ? `<div class="detail-row"><span>${t('RPM / Speed', 'আর পি এম')}</span><strong>${esc(c.rpm)}</strong></div>` : ''}
      <div class="detail-row"><span>${t('Starter Type', 'স্টার্টার টাইপ')}</span><strong>${esc(starterFullLabel(c.starterType))}</strong></div>
      <div class="detail-row"><span>${t('Location / Area', 'লোকেশন / এরিয়া')}</span><strong>${esc(c.locationArea || '—')}</strong></div>
      <div class="detail-row"><span>${t('Remarks / Notes', 'মন্তব্য / নোট')}</span><strong>${esc(c.remarks || '—')}</strong></div>

      <h3 class="section-label">${t('Maintenance Notes (Technician)', 'রক্ষণাবেক্ষণ নোট (টেকনিশিয়ান)')}</h3>
      <div class="field">
        <textarea id="m-notes" rows="2" placeholder="${t('Write load current, trip history or servicing note...', 'কারেন্ট লোড বা সার্ভিসিং নোট লিখুন...')}">${esc(c.userNotes || '')}</textarea>
      </div>
      <button id="m-save-notes" class="btn btn-primary" style="width:100%;" type="button">${t('Save Notes', 'নোট সংরক্ষণ করুন')}</button>

      <div class="btn-row">
        <button id="m-edit" class="btn btn-outline" type="button">${t('Edit Circuit', 'এডিট করুন')}</button>
        <button id="m-delete" class="btn btn-danger" type="button">${t('Delete', 'মুছুন')}</button>
      </div>
    `);

    document.getElementById('m-close').onclick = closeModal;
    document.getElementById('m-copy').onclick = () => {
      navigator.clipboard?.writeText(summary).catch(() => {});
      showToast(t('Circuit details copied', 'সার্কিট বিবরণ কপি হয়েছে'));
    };
    document.getElementById('m-fav').onclick = () => {
      c.isFavorite = !c.isFavorite;
      saveLocalData();
      render();
      openDetailModal(c);
    };
    document.getElementById('m-save-notes').onclick = () => {
      c.userNotes = document.getElementById('m-notes').value;
      saveLocalData();
      render();
      showToast(t('Notes saved', 'নোট সংরক্ষিত হয়েছে'));
    };
    document.getElementById('m-edit').onclick = () => openEditModal(c);
    document.getElementById('m-delete').onclick = () => {
      state.circuits = state.circuits.filter((x) => circuitKey(x) !== circuitKey(c));
      saveLocalData();
      closeModal();
      render();
      showToast(t('Circuit deleted', 'সার্কিট মুছে ফেলা হয়েছে'));
    };
  }

  function openEditModal(existing = null) {
    const c = existing || {
      circuitId: '', panelNo: 'Panel-01', panelSide: 'Front Side', motorDescription: '',
      powerRating: '', ratedCurrent: '', voltage: '', rpm: '', starterType: 'DOL',
      locationArea: '', remarks: '', userNotes: '', isFavorite: false
    };
    const sideSel = c.panelSide === 'Back Side' ? 'Back Side' : 'Front Side';
    const starters = ['DOL', 'Star-Delta', 'VFD', 'Soft Starter', 'Reverse/Forward'];

    openModal(`
      <div class="sheet-header">
        <h3 style="margin:6px 0 12px;font-size:19px;">${existing ? t('Edit Motor Circuit', 'সার্কিট সম্পাদনা করুন') : t('Add New Motor Circuit', 'নতুন সার্কিট যুক্ত করুন')}</h3>
        <button id="e-close" class="icon-btn" type="button">
          <svg viewBox="0 0 24 24" class="icon"><path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>
        </button>
      </div>
      <div class="form-grid">
        <div class="field"><label>${t('Circuit ID *', 'সার্কিট আইডি *')}</label><input id="e-cid" value="${esc(c.circuitId)}" placeholder="P362M" /></div>
        <div class="field"><label>${t('Panel No *', 'প্যানেল নম্বর *')}</label><input id="e-panel" value="${esc(c.panelNo)}" placeholder="Panel-01" /></div>
      </div>
      <div class="field">
        <label>${t('Panel Side', 'প্যানেল সাইড')}</label>
        <div class="seg-row">
          <button type="button" class="seg-btn ${sideSel === 'Front Side' ? 'active' : ''}" data-eside="Front Side">${t('Front Side', 'সামনের দিক')}</button>
          <button type="button" class="seg-btn ${sideSel === 'Back Side' ? 'active' : ''}" data-eside="Back Side">${t('Back Side', 'পেছনের দিক')}</button>
        </div>
      </div>
      <div class="field"><label>${t('Motor Description', 'মোটরের বিবরণ')}</label><input id="e-desc" value="${esc(c.motorDescription)}" /></div>
      <div class="form-grid">
        <div class="field"><label>${t('Power Rating', 'পাওয়ার রেটিং')}</label><input id="e-power" value="${esc(c.powerRating)}" placeholder="45 KW" /></div>
        <div class="field"><label>${t('Rated Current', 'রেটেড কারেন্ট')}</label><input id="e-amp" value="${esc(c.ratedCurrent)}" placeholder="65 A" /></div>
        <div class="field"><label>${t('Voltage', 'ভোল্টেজ')}</label><input id="e-volt" value="${esc(c.voltage)}" placeholder="500 V" /></div>
        <div class="field"><label>${t('RPM / Speed', 'আর পি এম')}</label><input id="e-rpm" value="${esc(c.rpm)}" placeholder="1470 RPM" /></div>
      </div>
      <div class="field">
        <label>${t('Starter Type', 'স্টার্টার টাইপ')}</label>
        <div class="chip-row" style="padding:4px 0;">
          ${starters.map((s) => `<button type="button" class="chip ${c.starterType === s ? 'active' : ''}" data-estarter="${s}">${s}</button>`).join('')}
        </div>
      </div>
      <div class="field"><label>${t('Location / Area', 'লোকেশন / এরিয়া')}</label><input id="e-loc" value="${esc(c.locationArea)}" /></div>
      <div class="field"><label>${t('Remarks', 'মন্তব্য')}</label><textarea id="e-rem" rows="2">${esc(c.remarks)}</textarea></div>
      <div class="btn-row">
        <button id="e-cancel" class="btn btn-outline" type="button">${t('Cancel', 'বাতিল')}</button>
        <button id="e-save" class="btn btn-primary" type="button">${t('Save', 'সংরক্ষণ করুন')}</button>
      </div>
    `);

    let chosenSide = sideSel;
    let chosenStarter = c.starterType || 'DOL';

    document.querySelectorAll('[data-eside]').forEach((b) => b.onclick = () => {
      chosenSide = b.dataset.eside;
      document.querySelectorAll('[data-eside]').forEach((x) => x.classList.toggle('active', x === b));
    });
    document.querySelectorAll('[data-estarter]').forEach((b) => b.onclick = () => {
      chosenStarter = b.dataset.estarter;
      document.querySelectorAll('[data-estarter]').forEach((x) => x.classList.toggle('active', x === b));
    });
    document.getElementById('e-close').onclick = closeModal;
    document.getElementById('e-cancel').onclick = closeModal;
    document.getElementById('e-save').onclick = () => {
      const cid = document.getElementById('e-cid').value.trim();
      const panel = document.getElementById('e-panel').value.trim();
      if (!cid || !panel) {
        showToast(t('Circuit ID and Panel No required', 'সার্কিট আইডি ও প্যানেল নম্বর আবশ্যক'));
        return;
      }
      const next = {
        slNo: existing?.slNo || 999,
        circuitId: cid,
        panelNo: panel,
        panelSide: chosenSide,
        motorDescription: document.getElementById('e-desc').value.trim(),
        powerRating: document.getElementById('e-power').value.trim(),
        ratedCurrent: document.getElementById('e-amp').value.trim(),
        voltage: document.getElementById('e-volt').value.trim(),
        rpm: document.getElementById('e-rpm').value.trim(),
        starterType: chosenStarter,
        locationArea: document.getElementById('e-loc').value.trim(),
        remarks: document.getElementById('e-rem').value.trim(),
        userNotes: existing?.userNotes || '',
        isFavorite: Boolean(existing?.isFavorite)
      };
      if (existing) {
        const oldKey = circuitKey(existing);
        const idx = state.circuits.findIndex((x) => circuitKey(x) === oldKey);
        if (idx >= 0) state.circuits[idx] = next;
      } else {
        state.circuits.unshift(next);
      }
      saveLocalData();
      closeModal();
      render();
      showToast(t('Saved locally', 'সংরক্ষণ করা হয়েছে'));
    };
  }

  function downloadFile(name, content, type) {
    const blob = new Blob([content], { type });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = name;
    a.click();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
  }

  function openSyncModal() {
    openModal(`
      <div class="sheet-header">
        <h3 style="margin:6px 0 8px;font-size:19px;">${t('Auto-Sync & Data Backup', 'অটো-সিঙ্ক ও ডেটা ব্যাকআপ')}</h3>
        <button id="s-close" class="icon-btn" type="button">
          <svg viewBox="0 0 24 24" class="icon"><path d="M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"/></svg>
        </button>
      </div>
      <div class="info-banner" style="margin:8px 0 12px;">
        <strong>${esc(state.syncMessage || t('Ready', 'প্রস্তুত'))}</strong>
        ${state.lastSyncAt ? t(`Last sync: ${new Date(state.lastSyncAt).toLocaleString()}`, `সর্বশেষ সিঙ্ক: ${new Date(state.lastSyncAt).toLocaleString()}`) : t('No sync yet', 'এখনো সিঙ্ক হয়নি')}
        <br/>${t(`Total circuits: ${state.circuits.length}`, `মোট সার্কিট: ${state.circuits.length} টি`)}
      </div>
      <p style="font-size:12px;color:var(--text-muted);margin:0 0 10px;">
        ${t('Every push to GitHub automatically updates both app design and motor data without reinstalling or losing saved notes.', 'GitHub-এ পুশ করলেই অ্যাপ আনইনস্টল করা বা নোট হারানো ছাড়াই ডিজাইন ও মোটরের সব তথ্য অটোমেটিক আপডেট হবে।')}
      </p>
      <button id="s-now" class="btn btn-primary" style="width:100%;" type="button">${t('Check for Updates Now', 'এখনই আপডেট চেক করুন')}</button>
      <div class="btn-row">
        <button id="s-exp-json" class="btn btn-soft" type="button">${t('Export motors.json', 'motors.json ডাউনলোড')}</button>
        <button id="s-exp-csv" class="btn btn-soft" type="button">${t('Export CSV', 'CSV ডাউনলোড')}</button>
      </div>
    `);

    document.getElementById('s-close').onclick = closeModal;
    document.getElementById('s-now').onclick = async () => {
      await syncFromFeed(true);
      if ('serviceWorker' in navigator) {
        const reg = await navigator.serviceWorker.getRegistration();
        if (reg) reg.update().catch(() => {});
      }
      openSyncModal();
    };
    document.getElementById('s-exp-json').onclick = () => {
      const payload = JSON.stringify({
        version: 2,
        updatedAt: new Date().toISOString(),
        circuits: state.circuits.map(({ userNotes, isFavorite, ...rest }) => rest)
      }, null, 2);
      downloadFile('motors.json', payload, 'application/json');
    };
    document.getElementById('s-exp-csv').onclick = () => {
      const escCsv = (v) => {
        const s = String(v ?? '').replace(/\r?\n/g, ' ');
        return /[",]/.test(s) ? `"${s.replace(/"/g, '""')}"` : s;
      };
      const header = 'Sl. No.,Panel No.,Panel Side,Circuit / Motor ID,Motor Description,Power Rating (KW),Speed (RPM),Voltage,Rated current (AMP),Starter Type,Location / Area,Remarks / Notes';
      const rows = state.circuits.map((c) => [
        c.slNo, c.panelNo, c.panelSide, c.circuitId, c.motorDescription,
        c.powerRating, c.rpm, c.voltage, c.ratedCurrent, c.starterType, c.locationArea, c.remarks
      ].map(escCsv).join(','));
      downloadFile('motors.csv', [header, ...rows].join('\n'), 'text/csv;charset=utf-8');
    };
  }

  function render() {
    applyTheme();
    updateChromeText();
    const root = document.getElementById('main-content');
    if (state.tab === 'circuits') renderCircuitsTab(root);
    else if (state.tab === 'panels') renderPanelsTab(root);
    else if (state.tab === 'saved') renderSavedTab(root);
    else renderStatsTab(root);
  }

  function openDrawer() {
    document.getElementById('menu-drawer').classList.add('open');
    document.getElementById('menu-drawer').setAttribute('aria-hidden', 'false');
    document.getElementById('drawer-backdrop').classList.remove('hidden');
  }

  function closeDrawer() {
    document.getElementById('menu-drawer').classList.remove('open');
    document.getElementById('menu-drawer').setAttribute('aria-hidden', 'true');
    document.getElementById('drawer-backdrop').classList.add('hidden');
  }

  function bindGlobalEvents() {
    document.getElementById('menu-btn').onclick = openDrawer;
    document.getElementById('drawer-close-btn').onclick = closeDrawer;
    document.getElementById('drawer-backdrop').onclick = closeDrawer;
    document.getElementById('modal-backdrop').onclick = closeModal;

    document.getElementById('menu-sync-btn').onclick = () => {
      closeDrawer();
      openSyncModal();
    };
    document.getElementById('lang-en-btn').onclick = () => {
      state.isBengali = false;
      localStorage.setItem(STORAGE_KEYS.lang, 'false');
      render();
    };
    document.getElementById('lang-bn-btn').onclick = () => {
      state.isBengali = true;
      localStorage.setItem(STORAGE_KEYS.lang, 'true');
      render();
    };
    document.getElementById('theme-light-btn').onclick = () => {
      state.isDark = false;
      localStorage.setItem(STORAGE_KEYS.dark, 'false');
      render();
    };
    document.getElementById('theme-dark-btn').onclick = () => {
      state.isDark = true;
      localStorage.setItem(STORAGE_KEYS.dark, 'true');
      render();
    };

    document.querySelectorAll('.nav-item').forEach((btn) => btn.onclick = () => {
      state.tab = btn.dataset.tab;
      render();
    });

    const searchInput = document.getElementById('search-input');
    const searchOverlay = document.getElementById('search-overlay');
    const handleInstantSearch = () => {
      if (state.searchQuery === searchInput.value) return;
      state.searchQuery = searchInput.value;
      updateChromeText();
      // Instant live update right above the search box (zero waiting for Enter/Search key!)
      renderQuickSearchResults();
    };
    searchInput.addEventListener('input', handleInstantSearch);
    searchInput.addEventListener('compositionupdate', handleInstantSearch);
    searchInput.addEventListener('compositionend', handleInstantSearch);
    searchInput.addEventListener('keyup', handleInstantSearch);
    searchInput.onkeydown = (e) => {
      if (e.key === 'Enter') {
        e.preventDefault();
        state.tab = 'circuits';
        state.sideFilter = 'All';
        state.starterFilter = 'All';
        state.visibleCount = 40;
        closeSearchPopup();
        render();
        scrollMainToTop();
      } else if (e.key === 'Escape') {
        closeSearchPopup();
      }
    };
    document.getElementById('clear-search-btn').onclick = () => {
      state.searchQuery = '';
      state.visibleCount = 40;
      searchInput.value = '';
      updateChromeText();
      renderQuickSearchResults();
      searchInput.focus({ preventScroll: true });
    };
    document.getElementById('search-close-btn').onclick = () => {
      closeSearchPopup();
      state.visibleCount = 40;
      render();
      scrollMainToTop();
    };
    document.getElementById('search-apply-btn').onclick = () => {
      state.tab = 'circuits';
      state.sideFilter = 'All';
      state.starterFilter = 'All';
      state.visibleCount = 40;
      closeSearchPopup();
      render();
      scrollMainToTop();
    };
    searchOverlay.onclick = (e) => {
      if (e.target === searchOverlay) {
        closeSearchPopup();
        state.visibleCount = 40;
        render();
        scrollMainToTop();
      }
    };
    document.getElementById('fab-search-btn').onclick = () => {
      if (state.searchOpen) {
        closeSearchPopup();
        state.visibleCount = 40;
        render();
      } else {
        openSearchPopup();
      }
    };
    document.getElementById('fab-add-btn').onclick = () => openEditModal(null);

    if (window.visualViewport) {
      window.visualViewport.addEventListener('resize', syncVisualViewport);
      window.visualViewport.addEventListener('scroll', syncVisualViewport);
    }

    window.addEventListener('online', () => {
      syncFromFeed(false);
      if ('serviceWorker' in navigator) {
        navigator.serviceWorker.getRegistration().then((r) => r && r.update()).catch(() => {});
      }
    });
    window.addEventListener('offline', () => {
      state.syncStatus = 'offline';
      state.syncMessage = t('Offline — using saved data', 'অফলাইন — সংরক্ষিত তথ্য চালু আছে');
      updateChromeText();
    });
  }

  function registerServiceWorker() {
    if (!('serviceWorker' in navigator)) return;
    navigator.serviceWorker.register('./sw.js', { scope: './' })
      .then((reg) => {
        setTimeout(() => reg.update().catch(() => {}), 4000);
      })
      .catch(() => {});
    navigator.serviceWorker.addEventListener('message', (event) => {
      if (event.data && event.data.type === 'SW_UPDATED') {
        showToast(t('Update ready — reopen app to apply', 'নতুন আপডেট প্রস্তুত — পুনরায় খুললে চালু হবে'));
      }
    });
  }

  // Instant Boot: paint immediately from localStorage, sync silently in background
  loadLocalData();
  state.isBootLoading = state.circuits.length === 0;
  bindGlobalEvents();
  render();
  if (state.isBootLoading) {
    syncFromFeed(false);
    registerServiceWorker();
  } else {
    setTimeout(() => {
      syncFromFeed(false);
      registerServiceWorker();
    }, 250);
  }
})();
