(function () {
  if (window.__netbirdMobileObserver) return;
  let queued = false;
  function setMobileHint(input, hint) {
    if (!input || !hint) return;
    if (!input.dataset.nbHint) {
      input.dataset.nbHint = input.placeholder;
      if (!input.hasAttribute('aria-label')) input.setAttribute('aria-label', input.placeholder);
    }
    const value = matchMedia('(max-width: 767px)').matches ? hint : input.dataset.nbHint;
    if (input.placeholder !== value) input.placeholder = value;
  }
  // Keep the dashboard buttons mounted so their popovers and event handlers stay intact.
  function layoutToolbar(bar) {
    const filter = bar.querySelector(':scope > [data-testid="table-filters-button"]');
    const refresh = bar.querySelector(':scope > button:has(.lucide-refresh-ccw)');
    const jobs = bar.closest('[id$="-content-peer-job"]');
    if (jobs || bar.closest('[id$="-content-accessible-peers"]')) {
      setMobileHint(bar.querySelector('[data-testid="table-search-input"]'), jobs ? 'Search jobs' : 'Search peers');
      if (refresh) refresh.setAttribute('aria-label', 'Refresh');
      const clear = bar.querySelector('[data-testid="reset-filters-and-search"]');
      if (clear) clear.setAttribute('aria-label', 'Reset filters and search');
      return;
    }
    const actions = bar.querySelector(':scope > .grow:has(button):not(:has(input))');
    const routes = location.pathname === '/network-routes' && actions?.querySelectorAll('button').length === 2;
    if (!filter || !refresh || !actions || (!routes && actions.querySelectorAll('button').length !== 1)) {
      bar.removeAttribute('data-nb-toolbar');
      return;
    }
    bar.dataset.nbToolbar = routes ? 'routes' : 'list';
    refresh.setAttribute('aria-label', 'Refresh');
    const reset = bar.querySelector(':scope > [data-testid="reset-filters-and-search"]');
    if (reset) reset.setAttribute('aria-label', 'Reset filters and search');
    const input = bar.querySelector('[data-testid="table-search-input"]');
    const shortHint = {'/peers': 'Search peers', '/dns/nameservers': 'Search DNS', '/network-routes': 'Search routes'};
    setMobileHint(input, shortHint[location.pathname]);
  }
  function installSortControls(table, headers) {
    const area = table.closest('.table-fixed-scroll');
    // Peer routes have sortable headings but no search bar. Keep the sort
    // control outside the table's clipped, horizontally scrolling wrapper.
    const standalone = table.dataset.mobileType === 'peer-route';
    const bar = standalone ? area : area && area.querySelector(':scope > .flex:has([data-testid="table-search-input"])');
    if (!bar) return;
    const ths = Array.from(table.querySelectorAll('thead th'));
    const sortable = ths.map(function (th, i) {
      return { index: i, name: headers[i] || th.getAttribute('aria-label') || th.getAttribute('title') || '', target: th.querySelector('.cursor-pointer') };
    }).filter(function (entry) { return entry.name && entry.target && !entry.target.querySelector('[role=checkbox]'); });
    const checkbox = table.querySelector('thead [role="checkbox"]');
    if (!sortable.length && !checkbox) return;
    const signature = sortable.map(function (entry) { return entry.index + ':' + entry.name; }).join('|') + ':' + !!checkbox;
    let tools = bar.querySelector(':scope > .nb-sort-tools');
    if (tools && (tools.__nbTable !== table || tools.dataset.signature !== signature)) { tools.remove(); tools = null; }
    if (!tools) {
      tools = document.createElement('div'); tools.className = 'nb-sort-tools'; tools.dataset.signature = signature; tools.__nbTable = table;
      if (checkbox) {
        const select = document.createElement('button'); select.type = 'button'; select.className = 'nb-select-all'; select.setAttribute('role', 'checkbox');
        const sync = function () { select.setAttribute('aria-checked', checkbox.getAttribute('aria-checked') || 'false'); select.disabled = checkbox.disabled; };
        select.setAttribute('aria-label', 'Select all');
        select.innerHTML = '<span class="nb-check" aria-hidden="true"></span><span>Select all</span>';
        select.addEventListener('click', function () { checkbox.click(); requestAnimationFrame(sync); });
        new MutationObserver(sync).observe(checkbox, { attributes: true, attributeFilter: ['aria-checked', 'disabled'] });
        sync(); tools.appendChild(select);
      }
      if (sortable.length) {
        const details = document.createElement('details'); details.className = 'nb-sort';
        const summary = document.createElement('summary'); summary.textContent = 'Sort'; summary.setAttribute('aria-label', 'Sort list'); details.appendChild(summary);
        const menu = document.createElement('div'); menu.className = 'nb-sort-menu';
        sortable.forEach(function (entry) {
          const button = document.createElement('button'); button.type = 'button'; button.textContent = entry.name; button.dataset.name = entry.name;
          button.addEventListener('click', function () {
            const current = table.querySelectorAll('thead th')[entry.index];
            const target = current && (current.querySelector('.cursor-pointer') || current);
            if (target) {
              target.click();
              requestAnimationFrame(function () {
                const header = table.querySelectorAll('thead th')[entry.index];
                const arrow = header && header.querySelector('.tabler-icon-sort-descending') ? ' ↓' : ' ↑';
                summary.textContent = 'Sort' + arrow;
                summary.setAttribute('aria-label', 'Sort: ' + entry.name + arrow);
                menu.querySelectorAll('button').forEach(function (item) {
                  item.toggleAttribute('data-selected', item === button);
                  item.textContent = item.dataset.name + (item === button ? arrow : '');
                });
              });
            }
            details.open = false;
          });
          menu.appendChild(button);
        });
        details.appendChild(menu); tools.appendChild(details);
      }
      if (standalone) bar.prepend(tools);
      else bar.appendChild(tools);
    }
    table.setAttribute('data-mobile-sort', 'true');
  }
  function update() {
    queued = false;
    document.documentElement.dataset.nbPage = location.pathname === '/team/user' ? 'user-detail' : (location.pathname === '/control-center' ? 'control-center' : '');
    setMobileHint(document.querySelector('[data-testid="dns-groups-selector-search"]'), 'Search or add group');
    document.querySelectorAll('.react-flow').forEach(function (flow) {
      if (flow.querySelector('.nb-map-zoom')) return;
      const controls = document.createElement('div');
      controls.className = 'nb-map-zoom';
      [['+', -300, 'Увеличить схему'], ['−', 300, 'Уменьшить схему']].forEach(function (item) {
        const button = document.createElement('button');
        button.type = 'button'; button.textContent = item[0]; button.setAttribute('aria-label', item[2]);
        button.addEventListener('click', function () {
          const pane = flow.querySelector('.react-flow__pane');
          if (!pane) return;
          const rect = pane.getBoundingClientRect();
          pane.dispatchEvent(new WheelEvent('wheel', {deltaY: item[1], clientX: rect.left + rect.width / 2, clientY: rect.top + rect.height / 2, bubbles: true, cancelable: true, view: window}));
        });
        controls.appendChild(button);
      });
      flow.appendChild(controls);
    });
    document.querySelectorAll('.table-fixed-scroll > .flex:has([data-testid="table-search-input"])').forEach(layoutToolbar);
    document.querySelectorAll('.table-fixed-scroll table').forEach(function (table) {
      const headers = Array.from(table.querySelectorAll('thead th')).map(function (h) { return h.textContent.trim().replace(/\s+/g, ' '); });
      const rows = Array.from(table.querySelectorAll('tbody > tr[data-row-id]'));
      if (!headers.length || !rows.length || rows.some(function (r) { return r.children.length !== headers.length || r.querySelector('td[colspan]'); })) {
        table.removeAttribute('data-mobile-type'); return;
      }
      Array.from(table.querySelectorAll('thead th')).forEach(function (th, i) { th.toggleAttribute('data-mobile-empty', !headers[i] && !th.querySelector('[role=checkbox], input, button, svg')); });
      const headerKey = headers.map(function (h) { return h.toUpperCase(); }).join('|');
      let type = 'generic';
      if (headerKey === 'NAME|NETWORK|DISTRIBUTION GROUPS|ACTIVE|' &&
          table.closest('[role="tabpanel"][id$="-content-network-routes"]')) type = 'peer-route';
      if (headerKey === 'NAME|MATCH DOMAINS|NAMESERVERS|GROUPS|') type = 'dns';
      if (headerKey === '|NAME|ADDRESS|GROUPS|LAST SEEN|VERSION||' && table.querySelector('[data-testid="peer-name-cell"]')) type = 'peer';
      if (headerKey === 'NAME|ADDRESS|LAST SEEN|OS' && table.querySelector('[data-testid="peer-name-cell"]')) type = 'user-peer';
      if (headerKey === 'NAME|ACTIVE|SOURCES|DIRECTION|DESTINATIONS|PROTO & PORTS|') type = 'policy';
      if (headerKey === 'NAME|ROLE|STATUS|GROUPS|LAST LOGIN|' && table.querySelector('[data-testid="user-name-cell"]')) type = 'user';
      if (location.pathname === '/groups' && headers.length === 11 && headers[1].toUpperCase() === 'NAME' && rows.every(function (r) { return !!r.children[0].querySelector('[role=checkbox]'); })) type = 'group';
      if (type === 'group') {
        ['', 'Name', 'Users', 'Peers', 'Policies', 'Network Resources', 'Network Routes', 'Nameservers', 'Zones', 'Setup Keys', ''].forEach(function (name, i) {
          if (name && i > 1) { headers[i] = name; var th = table.querySelectorAll('thead th')[i]; th.setAttribute('aria-label', name); th.setAttribute('title', name); }
        });
      }
      table.setAttribute('data-mobile-type', type);
      installSortControls(table, headers);
      table.setAttribute('data-mobile-actions', String(!headers[headers.length - 1] && rows.every(function (r) { return !!r.lastElementChild.querySelector('button'); })));
      rows.forEach(function (row) { Array.from(row.children).forEach(function (cell, i) { cell.setAttribute('data-mobile-label', headers[i]); cell.removeAttribute('data-mobile-wide'); }); });
      if (type === 'generic' || type === 'user') requestAnimationFrame(function () {
        rows.forEach(function (row) { Array.from(row.children).slice(1, -1).forEach(function (cell) {
          if (cell.clientWidth > 0 && cell.scrollWidth > cell.clientWidth + 2) cell.setAttribute('data-mobile-wide', '');
        }); });
      });
    });
  }
  function schedule() { if (!queued) { queued = true; requestAnimationFrame(update); } }
  window.__netbirdMobileObserver = new MutationObserver(schedule);
  window.__netbirdMobileObserver.observe(document.documentElement, { childList: true, subtree: true });
  window.addEventListener('resize', schedule);
  document.addEventListener('pointerdown', function (event) {
    document.querySelectorAll('.nb-sort[open]').forEach(function (details) { if (!details.contains(event.target)) details.open = false; });
  });
  document.addEventListener('keydown', function (event) {
    if (event.key === 'Escape') document.querySelectorAll('.nb-sort[open]').forEach(function (details) { details.open = false; });
  });
  schedule();
})();
