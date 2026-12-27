/**
 * Loopa PWA lightweight zero-dependency build & minification script (LOOPA-026).
 * Copies static assets to website/dist/ and minifies CSS & JS safely (preserving ES modules).
 *
 * Usage: node website/build.mjs
 * Note: For tree-shaking / full bundling, swap in esbuild or Vite with the same output dir.
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const SRC_DIR = __dirname;
const DIST_DIR = path.join(SRC_DIR, 'dist');

function minifyCss(css) {
  // Preserve quoted strings, url(...), and calc(...) expressions verbatim where
  // whitespace around '+' and '-' is syntactically required by CSS Values spec.
  const tokens = [];
  const protect = (match) => {
    const idx = tokens.push(match) - 1;
    return `\u0000CSS_TOK_${idx}\u0000`;
  };

  let out = css
    .replace(/\/\*[\s\S]*?\*\//g, '')
    .replace(/"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'/g, protect)
    .replace(/url\([^)]*\)/gi, protect)
    .replace(/calc\([^;{}]*\)/gi, (calcExpr) => {
      // Collapse runs of whitespace inside calc() while keeping single spaces around + / -
      const normalized = calcExpr
        .replace(/\s+/g, ' ')
        .replace(/\(\s+/g, '(')
        .replace(/\s+\)/g, ')')
        .replace(/\s*([*/])\s*/g, '$1')
        .trim();
      return protect(normalized);
    });

  out = out
    .replace(/\s+/g, ' ')
    .replace(/\s*([{}:;,>~+])\s*/g, '$1')
    .replace(/;}/g, '}')
    .trim();

  return out.replace(/\u0000CSS_TOK_(\d+)\u0000/g, (_, idx) => tokens[Number(idx)]);
}

function copyRecursive(src, dest) {
  const stat = fs.statSync(src);
  if (stat.isDirectory()) {
    const base = path.basename(src);
    if (base === 'dist' || base === 'node_modules') return;
    fs.mkdirSync(dest, { recursive: true });
    for (const entry of fs.readdirSync(src)) {
      copyRecursive(path.join(src, entry), path.join(dest, entry));
    }
    return;
  }

  const ext = path.extname(src).toLowerCase();
  const base = path.basename(src);
  if (base === 'build.mjs') return;

  fs.mkdirSync(path.dirname(dest), { recursive: true });
  if (ext === '.css') {
    const raw = fs.readFileSync(src, 'utf8');
    fs.writeFileSync(dest, minifyCss(raw), 'utf8');
    return;
  }

  fs.copyFileSync(src, dest);
}

async function run() {
  let esbuild = null;
  try {
    esbuild = (await import('esbuild')).default;
  } catch {
    esbuild = null;
  }

  if (fs.existsSync(DIST_DIR)) {
    fs.rmSync(DIST_DIR, { recursive: true, force: true });
  }
  fs.mkdirSync(DIST_DIR, { recursive: true });
  copyRecursive(SRC_DIR, DIST_DIR);

  const cssFiles = [];
  const jsFiles = [];
  function walk(dir) {
    for (const entry of fs.readdirSync(dir)) {
      const full = path.join(dir, entry);
      if (fs.statSync(full).isDirectory()) walk(full);
      else if (full.endsWith('.css')) cssFiles.push(full);
      else if (full.endsWith('.js')) jsFiles.push(full);
    }
  }
  walk(DIST_DIR);

  if (esbuild) {
    for (const file of jsFiles) {
      const rel = path.relative(DIST_DIR, file).replace(/\\/g, '/');
      const isModule = rel.startsWith('js/views/') || file.endsWith('app.js') || file.endsWith('splash.js') || file.endsWith('backend-adapter.js') || file.endsWith('i18n.js') || file.endsWith('portability.js') || file.endsWith('collection-icons.js') || file.endsWith('dom-utils.js') || file.endsWith('router.js') || file.endsWith('modals.js');
      const code = fs.readFileSync(file, 'utf8');
      const result = await esbuild.transform(code, {
        minify: true,
        loader: 'js',
        format: isModule ? 'esm' : undefined,
        target: 'es2020',
      });
      fs.writeFileSync(file, result.code, 'utf8');
    }
    console.log(`[loopa-build] Built with esbuild minification -> ${DIST_DIR}`);
  } else {
    console.log(`[loopa-build] Built ${cssFiles.length} minified CSS & ${jsFiles.length} JS files -> ${DIST_DIR} (install esbuild for JS minification/tree-shaking)`);
  }

  let cssSrcBytes = 0;
  let cssDistBytes = 0;
  for (const distFile of cssFiles) {
    const rel = path.relative(DIST_DIR, distFile);
    cssSrcBytes += fs.statSync(path.join(SRC_DIR, rel)).size;
    cssDistBytes += fs.statSync(distFile).size;
  }
  let jsDistBytes = 0;
  for (const distFile of jsFiles) {
    jsDistBytes += fs.statSync(distFile).size;
  }
  console.log(`[loopa-build] CSS: ${cssSrcBytes} B -> ${cssDistBytes} B (${Math.round((1 - cssDistBytes / cssSrcBytes) * 100)}% smaller)`);
  console.log(`[loopa-build] JS dist total: ${jsDistBytes} B`);
}

run().catch((err) => {
  console.error('[loopa-build] Failed:', err);
  process.exit(1);
});
