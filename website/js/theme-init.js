(function () {
  var THEME_COLORS = {
    electric_lavender: { light: '#F8EEFF', dark: '#120B1A' },
    cobalt_coral: { light: '#F3F6FF', dark: '#091026' },
    acid_studio: { light: '#F6FBE8', dark: '#0D0F12' },
    acid_cardfolio: { light: '#F6FBE8', dark: '#0D0F12' },
    solar_cinema: { light: '#FFF6F0', dark: '#1A0D08' },
    solar_amber: { light: '#FFF6F0', dark: '#1A0D08' },
    cyan_surge: { light: '#F0FAFF', dark: '#081321' },
  };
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
    var tcMeta = document.querySelector('meta[name="theme-color"]');
    var entry = THEME_COLORS[pal] || THEME_COLORS.electric_lavender;
    if (tcMeta) tcMeta.content = th === 'dark' ? entry.dark : entry.light;
  } catch (e) {}
})();
