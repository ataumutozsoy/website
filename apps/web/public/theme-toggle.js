// The theme switch (spec 0006, R-3, AC-3). Loaded with `is:inline defer src`, so it runs once the
// page is parsed and is never inlined (CSP: docs/security.md). Without JavaScript the button stays
// hidden and the system preference applies. The choice is kept on this device only: no cookie,
// no request.
(function () {
  const root = document.documentElement;
  const button = document.querySelector('[data-theme-toggle]');
  if (!button) return;

  function active() {
    const chosen = root.getAttribute('data-theme');
    if (chosen === 'light' || chosen === 'dark') return chosen;
    const light = window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches;
    return light ? 'light' : 'dark';
  }

  function show() {
    button.setAttribute('aria-pressed', String(active() === 'light'));
  }

  button.addEventListener('click', function () {
    const next = active() === 'light' ? 'dark' : 'light';
    root.setAttribute('data-theme', next);
    try {
      window.localStorage.setItem('theme', next);
    } catch {
      // Storage is unavailable: the choice lasts for this page only.
    }
    show();
  });

  show();
  button.hidden = false;
})();
