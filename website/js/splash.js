/**
 * Loopa v3.1 — Unified "Ribbon Draw" Start Splash Animation (Web PWA)
 * Snappy pacing (1650ms reveal + 420ms exit handoff), Badge -> Wordmark lockup,
 * adaptive to the active M3 Expressive Color World & Light/Dark mode.
 */

const TOTAL_DURATION = 2070;

const clamp01 = (v) => Math.max(0, Math.min(1, v));
const seg = (t, start, end) => clamp01((t - start) / (end - start));
const easeOutCubic = (x) => 1 - Math.pow(1 - x, 3);
const easeInOutCubic = (x) => (x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2);
const easeOutBack = (x, s = 1.70158) => {
  const t = x - 1;
  return 1 + t * t * ((s + 1) * t + s);
};

export function initLoopaSplash() {
  const overlay = document.getElementById('loopaSplash');
  if (!overlay) return;

  const lockup = overlay.querySelector('.loopa-splash-lockup');
  const badgeWrap = overlay.querySelector('.loopa-splash-badge');
  const badgeBg = overlay.querySelector('.badge-bg');
  const badgeRing = overlay.querySelector('.badge-ring-stroke');
  const loopOuter = overlay.querySelector('.loop-outer');
  const loopInner = overlay.querySelector('.loop-inner');
  const orbOuterHead = overlay.querySelector('.orb-outer-head');
  const orbInnerHead = overlay.querySelector('.orb-inner-head');
  const playGroup = overlay.querySelector('.play-group');
  const wordmarkWrap = overlay.querySelector('.loopa-splash-wordmark');

  if (!lockup || !badgeWrap || !badgeBg || !loopOuter || !loopInner || !playGroup || !wordmarkWrap) {
    overlay.remove();
    return;
  }

  const outerLen = loopOuter.getTotalLength();
  const innerLen = loopInner.getTotalLength();

  const prefersReduced =
    window.matchMedia?.('(prefers-reduced-motion: reduce)').matches ||
    document.documentElement.dataset.reducedMotion === 'true';

  if (prefersReduced) {
    lockup.style.gap = '16px';
    wordmarkWrap.style.opacity = '1';
    wordmarkWrap.style.maxWidth = '132px';
    wordmarkWrap.style.clipPath = 'inset(0 0% 0 0)';
    wordmarkWrap.style.transform = 'translateX(0)';
    setTimeout(() => {
      overlay.style.transition = 'opacity 220ms ease';
      overlay.style.opacity = '0';
      setTimeout(() => overlay.remove(), 240);
    }, 450);
    return;
  }

  let startTime = null;

  function renderFrame(t) {
    const pBadge = easeOutBack(seg(t, 0, 440), 1.65);
    badgeBg.style.opacity = String(clamp01(seg(t, 0, 180)));
    badgeBg.style.transform = `scale(${0.58 + 0.42 * pBadge})`;

    if (badgeRing) {
      const ringGlow = Math.sin(seg(t, 160, 480) * Math.PI) * 0.42;
      badgeRing.style.stroke = `rgba(202, 148, 255, ${(0.34 + ringGlow).toFixed(2)})`;
    }

    const pOuter = easeInOutCubic(seg(t, 120, 780));
    const pInner = easeInOutCubic(seg(t, 340, 820));

    loopOuter.style.opacity = pOuter > 0.002 ? '1' : '0';
    loopOuter.style.strokeDasharray = String(outerLen);
    loopOuter.style.strokeDashoffset = String(outerLen * (1 - pOuter));

    loopInner.style.opacity = pInner > 0.002 ? '1' : '0';
    loopInner.style.strokeDasharray = String(innerLen);
    loopInner.style.strokeDashoffset = String(innerLen * (1 - pInner));

    if (orbOuterHead) {
      if (pOuter > 0.01 && pOuter < 0.99) {
        const ptO = loopOuter.getPointAtLength(outerLen * pOuter);
        orbOuterHead.setAttribute('cx', ptO.x.toFixed(2));
        orbOuterHead.setAttribute('cy', ptO.y.toFixed(2));
        orbOuterHead.style.opacity = '1';
      } else {
        orbOuterHead.style.opacity = '0';
      }
    }

    if (orbInnerHead) {
      if (pInner > 0.01 && pInner < 0.99) {
        const ptI = loopInner.getPointAtLength(innerLen * pInner);
        orbInnerHead.setAttribute('cx', ptI.x.toFixed(2));
        orbInnerHead.setAttribute('cy', ptI.y.toFixed(2));
        orbInnerHead.style.opacity = '1';
      } else {
        orbInnerHead.style.opacity = '0';
      }
    }

    const pPlay = easeOutBack(seg(t, 640, 960), 2.25);
    playGroup.style.opacity = String(clamp01(seg(t, 640, 760)));
    playGroup.style.transform = `scale(${0.12 + 0.88 * pPlay})`;

    const pRecoil = Math.sin(seg(t, 680, 980) * Math.PI);
    badgeWrap.style.transform = `scale(${1 + 0.032 * pRecoil})`;

    const pWord = easeOutCubic(seg(t, 840, 1340));
    lockup.style.gap = `${(16 * pWord).toFixed(2)}px`;
    wordmarkWrap.style.opacity = String(clamp01(seg(t, 860, 1140)));
    wordmarkWrap.style.maxWidth = `${(132 * pWord).toFixed(2)}px`;
    wordmarkWrap.style.clipPath = `inset(0 ${((1 - pWord) * 100).toFixed(1)}% 0 0)`;
    wordmarkWrap.style.transform = `translateX(${(-8 * (1 - pWord)).toFixed(2)}px)`;

    if (t > 1650) {
      const pExit = easeOutCubic(seg(t, 1650, TOTAL_DURATION));
      overlay.style.opacity = String(1 - pExit);
      overlay.style.transform = `scale(${1 + 0.065 * pExit})`;
    }
  }

  function tick(now) {
    if (startTime === null) startTime = now;
    const elapsed = now - startTime;
    if (elapsed >= TOTAL_DURATION) {
      overlay.remove();
      return;
    }
    renderFrame(elapsed);
    requestAnimationFrame(tick);
  }

  requestAnimationFrame(tick);
}

initLoopaSplash();
