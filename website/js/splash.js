/**
 * Loopa — Finalized "Runaway Loop" Start Splash Animation (Web PWA)
 * Syne Bold (800) character story: Badge Ribbon Draw + Runaway O2 + Spatial Exit.
 * Compresses timeline to 1280ms (exit handoff at 1050ms), runs once per session,
 * supports tap/click/Escape/Enter/Space skip, and avoids per-frame getPointAtLength / reflows.
 */

const STORY_DURATION = 3320;
const TOTAL_DURATION = 1280;
const EXIT_AT = 1050;
const TIME_SCALE = STORY_DURATION / TOTAL_DURATION;
const SESSION_KEY = 'loopa_splash_seen';

const clamp01 = (v) => Math.max(0, Math.min(1, v));
const seg = (t, start, end) => clamp01((t - start) / (end - start));
const lerp = (a, b, p) => a + (b - a) * p;
const easeOutCubic = (x) => 1 - Math.pow(1 - x, 3);
const easeOutQuart = (x) => 1 - Math.pow(1 - x, 4);
const easeOutQuint = (x) => 1 - Math.pow(1 - x, 5);
const easeInOutCubic = (x) => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);
const easeOutBack = (x, s = 1.70158) => {
  const u = x - 1;
  return 1 + u * u * ((s + 1) * u + s);
};
const jelly = (tLocal, dur, amp, freq) => {
  const p = seg(tLocal, 0, dur);
  return p <= 0 || p >= 1 ? 0 : Math.exp(-4.6 * p) * Math.sin(freq * p) * amp;
};

function markSplashSeen() {
  try {
    sessionStorage.setItem(SESSION_KEY, '1');
  } catch {}
}

function hasSeenSplash() {
  try {
    return sessionStorage.getItem(SESSION_KEY) === '1';
  } catch {
    return false;
  }
}

export function initLoopaSplash() {
  const overlay = document.getElementById('loopaSplash');
  if (!overlay) return;

  if (hasSeenSplash()) {
    overlay.remove();
    return;
  }

  const lockup = overlay.querySelector('.loopa-splash-lockup');
  const badgeWrap = overlay.querySelector('.loopa-splash-badge');
  const badgeBg = overlay.querySelector('.badge-bg');
  const badgeSheen = overlay.querySelector('.badge-sheen');
  const loopOuter = overlay.querySelector('.loop-outer');
  const loopInner = overlay.querySelector('.loop-inner');
  const orbLavHalo = overlay.querySelector('.orb-lav-halo');
  const orbLilacHalo = overlay.querySelector('.orb-lilac-halo');
  const playGroup = overlay.querySelector('.play-group');
  const wordmarkWrap = overlay.querySelector('.loopa-splash-wordmark');
  const fontRow = overlay.querySelector('.wordmark-font-row');
  const sparkStar = overlay.querySelector('.font-spark-star');
  const letters = fontRow
    ? [
        fontRow.querySelector('.fl-l'),
        fontRow.querySelector('.fl-o1'),
        fontRow.querySelector('.fl-o2'),
        fontRow.querySelector('.fl-p'),
        fontRow.querySelector('.fl-a'),
      ]
    : [];

  if (
    !lockup ||
    !badgeWrap ||
    !badgeBg ||
    !loopOuter ||
    !loopInner ||
    !playGroup ||
    !wordmarkWrap ||
    !fontRow ||
    letters.some((el) => !el)
  ) {
    markSplashSeen();
    overlay.remove();
    return;
  }

  let finished = false;
  let rafId = null;

  const dismiss = () => {
    if (finished) return;
    finished = true;
    markSplashSeen();
    if (rafId !== null) {
      cancelAnimationFrame(rafId);
      rafId = null;
    }
    overlay.removeEventListener('click', onSkipClick);
    window.removeEventListener('keydown', onSkipKey, true);
    overlay.remove();
  };

  const onSkipClick = () => dismiss();
  const onSkipKey = (ev) => {
    if (ev.key === 'Escape' || ev.key === 'Enter' || ev.key === ' ') {
      dismiss();
    }
  };

  overlay.addEventListener('click', onSkipClick);
  window.addEventListener('keydown', onSkipKey, true);

  // Measure SVG ribbon lengths once and drive stroke reveal strictly via CSS stroke-dashoffset
  const outerLen = loopOuter.getTotalLength();
  const innerLen = loopInner.getTotalLength();
  loopOuter.style.strokeDasharray = `${outerLen.toFixed(2)}`;
  loopOuter.style.strokeDashoffset = `${outerLen.toFixed(2)}`;
  loopOuter.style.opacity = '1';
  loopInner.style.strokeDasharray = `${innerLen.toFixed(2)}`;
  loopInner.style.strokeDashoffset = `${innerLen.toFixed(2)}`;
  loopInner.style.opacity = '1';

  // Hide legacy per-frame getPointAtLength halo nodes (zero geometry queries in rAF)
  if (orbLavHalo) orbLavHalo.style.opacity = '0';
  if (orbLilacHalo) orbLilacHalo.style.opacity = '0';

  // Batch all layout reads once upfront (never inside rAF)
  let measuredCenters = [10, 34, 58, 82, 106];
  let glideShift = -88;
  let fontSizeScale = 1;
  const measureOnce = () => {
    if (finished || !overlay.isConnected) return;
    measuredCenters = letters.map((el) => el.offsetLeft + el.offsetWidth / 2);
    const marginLeft = parseFloat(getComputedStyle(wordmarkWrap).marginLeft) || 16;
    const rowWidth = fontRow.offsetWidth || 150;
    const badgeW = badgeWrap.offsetWidth || 88;
    const fontPx = parseFloat(getComputedStyle(fontRow).fontSize) || 26;
    fontSizeScale = fontPx / 26;
    let shift = -(marginLeft + rowWidth) / 2;
    const rightExtent = badgeW / 2 + marginLeft + rowWidth + shift;
    const halfViewport = Math.max(120, window.innerWidth / 2 - 12);
    if (rightExtent > halfViewport) {
      shift -= rightExtent - halfViewport;
    }
    glideShift = shift;
    if (sparkStar) {
      sparkStar.style.left = `${((measuredCenters[1] + measuredCenters[2]) / 2).toFixed(2)}px`;
    }
  };
  measureOnce();
  if (document.fonts?.load) {
    document.fonts.load("800 26px 'Syne'").then(measureOnce).catch(() => {});
  }

  // Trigger CSS stroke-dashoffset ribbon draws on the compositor (double-rAF avoids coalescing)
  const outerDurMs = Math.round((740 - 110) / TIME_SCALE);
  const outerDelayMs = Math.round(110 / TIME_SCALE);
  const innerDurMs = Math.round((820 - 330) / TIME_SCALE);
  const innerDelayMs = Math.round(330 / TIME_SCALE);
  loopOuter.style.transition = `stroke-dashoffset ${outerDurMs}ms cubic-bezier(0.65, 0, 0.35, 1) ${outerDelayMs}ms`;
  loopInner.style.transition = `stroke-dashoffset ${innerDurMs}ms cubic-bezier(0.65, 0, 0.35, 1) ${innerDelayMs}ms`;
  requestAnimationFrame(() => {
    requestAnimationFrame(() => {
      if (finished || !overlay.isConnected) return;
      loopOuter.style.strokeDashoffset = '0';
      loopInner.style.strokeDashoffset = '0';
    });
  });

  function setPose(i, op, tx, ty, rot, sx, sy) {
    const el = letters[i];
    el.style.opacity = String(op.toFixed(3));
    el.style.transform = `translate3d(${tx.toFixed(2)}px, ${ty.toFixed(2)}px, 0) rotate(${rot.toFixed(1)}deg) scale(${sx.toFixed(3)}, ${sy.toFixed(3)})`;
  }

  function renderFrame(elapsedMs) {
    const t = elapsedMs * TIME_SCALE;
    const sc = fontSizeScale;

    // 1. Badge entrance (stroke draw runs via CSS stroke-dashoffset)
    const pBadge = easeOutBack(seg(t, 0, 420), 1.45);
    const rot = -5.5 * (1 - easeOutQuart(seg(t, 0, 400)));
    badgeBg.style.opacity = String(clamp01(seg(t, 0, 170)));
    badgeBg.style.transform = `scale(${(0.70 + 0.30 * pBadge).toFixed(4)})`;

    const pPlay = easeOutBack(seg(t, 650, 970), 2.2);
    playGroup.style.opacity = String(clamp01(seg(t, 650, 760)));
    playGroup.style.transform = `scale(${(0.16 + 0.84 * pPlay).toFixed(4)})`;

    if (badgeSheen) {
      if (t >= 740 && t <= 1180) {
        const pSheen = easeInOutCubic(seg(t, 740, 1180));
        // Parent <g> holds rotate(24 22 22), so horizontal translate glides along the rotated sheen axis
        badgeSheen.style.transform = `translate3d(${(10 + 98 * pSheen).toFixed(2)}px, 0, 0)`;
        badgeSheen.style.opacity = String((Math.sin(pSheen * Math.PI) * 0.9).toFixed(3));
      } else {
        badgeSheen.style.opacity = '0';
      }
    }

    const recoil = Math.sin(seg(t, 670, 910) * Math.PI) * 0.03;
    badgeWrap.style.transform = `rotate(${rot.toFixed(2)}deg) scale(${(1 + recoil).toFixed(4)})`;

    // 2. Lockup Centering Glide
    const pGlide = easeOutQuint(seg(t, 780, 1340));
    lockup.style.transform = `translate3d(${(glideShift * pGlide).toFixed(2)}px, 0, 0)`;

    // 3. Runaway Loop Story
    const c = measuredCenters;
    const startRollX = -(c[2] - 4 * sc);
    const footEndX = c[0] - c[2] + 8 * sc;
    const pBounceX = c[3] - c[2] - 8 * sc;

    const pL = easeOutBack(seg(t, 780, 1020), 1.45);
    setPose(0, clamp01(seg(t, 780, 890)), 0, 10 * sc * (1 - pL), 0, 1, 1);

    const pA = easeOutBack(seg(t, 945, 1185), 1.45);
    setPose(4, clamp01(seg(t, 945, 1055)), 0, 10 * sc * (1 - pA), 0, 1, 1);

    const peekAmt = easeOutCubic(seg(t, 1080, 1300)) * (1 - easeOutCubic(seg(t, 1780, 1980)));

    let o1Rot = 10 * peekAmt;
    let o1Tx = 2.0 * sc * peekAmt;
    if (t >= 2460 && t <= 2740) {
      const nudge = Math.sin(seg(t, 2460, 2700) * Math.PI);
      o1Rot += 6 * nudge;
      o1Tx += 2.2 * sc * nudge;
    }
    if (t >= 835) {
      const pO1 = easeOutBack(seg(t, 835, 1075), 1.45);
      setPose(1, clamp01(seg(t, 835, 945)), o1Tx, 10 * sc * (1 - pO1), o1Rot, 1, 1);
    }

    let pRot = -9 * peekAmt;
    let pTx = -1.6 * sc * peekAmt;
    let pSx = 1;
    let pSy = 1;
    if (t >= 1800) {
      const hit = jelly(t - 1800, 480, 1, 13);
      pRot += hit * 11;
      pTx += Math.max(0, hit * 3.5 * sc);
      pSx = 1 - hit * 0.14;
      pSy = 1 + hit * 0.12;
    }
    if (t >= 890) {
      const pP = easeOutBack(seg(t, 890, 1130), 1.45);
      setPose(3, clamp01(seg(t, 890, 1000)), pTx, 10 * sc * (1 - pP), pRot, pSx, pSy);
    }

    if (t >= 1180) {
      let tx = startRollX;
      let ty = 0;
      let rot2 = 0;
      let sx = 1;
      let sy = 1;
      let op2 = 1;

      if (t < 1520) {
        const p = easeInOutCubic(seg(t, 1180, 1520));
        tx = lerp(startRollX, footEndX, p);
        ty = -3.2 * sc;
        rot2 = lerp(-360, 0, p);
        op2 = clamp01(seg(t, 1180, 1260));
        sx = 1.08;
        sy = 0.93;
      } else if (t < 1820) {
        const p = seg(t, 1520, 1820);
        tx = lerp(footEndX, pBounceX, easeOutCubic(p));
        ty = lerp(-3.2 * sc, -2 * sc, p) - 18 * sc * Math.sin(p * Math.PI);
        rot2 = lerp(0, 290, p);
        const st = Math.sin(p * Math.PI) * 0.22;
        sx = 1 - st;
        sy = 1 + st;
      } else if (t < 2120) {
        const p = seg(t, 1820, 2120);
        tx = lerp(pBounceX, 0, easeOutQuart(p));
        ty = -7 * sc * Math.sin(p * Math.PI);
        rot2 = lerp(290, 380, easeOutCubic(p));
        const sq = jelly(t - 1820, 240, 0.28, 12);
        sx = Math.max(0.7, 1 - sq);
        sy = 1 / sx;
      } else if (t < 2300) {
        const pSquat = seg(t, 2210, 2300);
        tx = 0;
        rot2 = 20;
        sx = 1 + 0.22 * pSquat;
        sy = 1 - 0.18 * pSquat;
        ty = 1.8 * sc * pSquat;
      } else {
        const pHop = seg(t, 2300, 2540);
        tx = 0;
        ty = -9.5 * sc * Math.sin(pHop * Math.PI);
        rot2 = lerp(20, 0, easeOutBack(pHop, 1.8));
        const lsq = jelly(t - 2510, 320, 0.26, 14);
        sx = Math.max(0.75, 1 + lsq);
        sy = 1 / sx;
      }

      setPose(2, op2, tx, ty, rot2, sx, sy);
    }

    if (sparkStar) {
      const sp = seg(t, 2480, 2820);
      if (sp > 0 && sp < 1) {
        const s = Math.sin(sp * Math.PI);
        sparkStar.style.opacity = String((s * 0.95).toFixed(3));
        sparkStar.style.transform = `translate3d(-50%, ${(-6 * sc * easeOutCubic(sp)).toFixed(2)}px, 0) scale(${(0.4 + 0.85 * s).toFixed(3)}) rotate(${(70 * sp).toFixed(1)}deg)`;
      } else {
        sparkStar.style.opacity = '0';
      }
    }

    // 4. Spatial Exit Handoff
    if (elapsedMs > EXIT_AT) {
      const pExit = easeOutCubic(seg(elapsedMs, EXIT_AT, TOTAL_DURATION));
      overlay.style.opacity = String((1 - pExit).toFixed(4));
      overlay.style.transform = `scale(${(1 + 0.065 * pExit).toFixed(4)})`;
    }
  }

  let startTime = null;
  function tick(now) {
    if (finished || !overlay.isConnected) return;
    if (startTime === null) startTime = now;
    const elapsed = now - startTime;
    if (elapsed >= TOTAL_DURATION) {
      dismiss();
      return;
    }
    renderFrame(elapsed);
    rafId = requestAnimationFrame(tick);
  }

  rafId = requestAnimationFrame(tick);
}

initLoopaSplash();
