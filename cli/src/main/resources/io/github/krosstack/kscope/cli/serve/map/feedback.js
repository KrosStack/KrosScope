const latest = new WeakMap();
let intent = {};
const moveOn = () => { intent = {}; };

for (const event of ["focusin", "pointerdown", "keydown", "input", "wheel"]) {
  document.addEventListener(event, moveOn, { capture: true });
}
window.addEventListener("blur", moveOn);
window.addEventListener("pagehide", moveOn);

export function pendingFeedback(target, signal) {
  const request = {};
  const started = intent;
  latest.set(target, request);
  const current = () => !signal.aborted && target.isConnected && latest.get(target) === request;
  return { current, active: () => current() && intent === started };
}
