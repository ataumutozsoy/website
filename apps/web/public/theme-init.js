// Sets the visitor's chosen theme before the first paint (spec 0006, R-3, AC-11). Loaded as a
// classic, blocking script in <head> with `is:inline src`: a bundled script would be deferred and
// paint the dark theme first (docs/conventions.md, Known traps). Only "light" and "dark" count.
(function () {
  try {
    const theme = window.localStorage.getItem('theme');
    if (theme === 'light' || theme === 'dark') {
      document.documentElement.setAttribute('data-theme', theme);
    }
  } catch {
    // Storage is unavailable (private mode, blocked): the system preference applies.
  }
})();
