(function () {
  try {
    var pal = localStorage.getItem('loopa_palette_v2') || 'electric_lavender';
    var rawTh = localStorage.getItem('loopa_theme_v2') || 'light';
    var th = rawTh;
    if (th === 'system') {
      th = window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light';
    }
    var csMeta = document.querySelector('meta[name="color-scheme"]');
    if (csMeta) csMeta.content = rawTh === 'system' ? 'light dark' : th;
    document.documentElement.dataset.palette = pal;
    document.documentElement.dataset.theme = th;
  } catch (e) {}
})();
