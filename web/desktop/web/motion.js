// How things move: every window over the page comes in with a small bounce, leaves fading and closes with a press
// outside it or Esc; and the results of a search slide to their new places instead of jumping.

const LEAVING = 130; // as long as the "closing" animation in motion.css
const still = () => matchMedia("(prefers-reduced-motion: reduce)").matches;

export function openModal(dialog) {
  dialog.classList.remove("closing");
  if (dialog.open) return;
  dialog.showModal();
  // A window without a box to type in takes the focus itself: no button looks chosen until Tab is pressed.
  if (dialog.hasAttribute("tabindex")) dialog.focus();
}

/** Closes with the animation; [then] runs once the window is really gone (the page behind can take the focus). */
export function closeModal(dialog, then) {
  if (!dialog.open || dialog.classList.contains("closing")) return;
  const done = () => {
    // Nothing to do if it was opened again, or closed at once, in the meantime.
    if (!dialog.classList.contains("closing")) return;
    dialog.classList.remove("closing");
    dialog.close();
    then?.();
  };
  dialog.classList.add("closing");
  if (still()) done();
  else setTimeout(done, LEAVING);
}

/** The rule of every modal: a press outside it, or Esc, closes it. */
export function dismissible(dialog) {
  dialog.addEventListener("pointerdown", (event) => {
    const box = dialog.getBoundingClientRect();
    const outside = event.clientX < box.left || event.clientX > box.right || event.clientY < box.top || event.clientY > box.bottom;
    if (event.target === dialog && outside) closeModal(dialog);
  });
  dialog.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || event.defaultPrevented) return;
    event.preventDefault();
    closeModal(dialog);
  });
}

const shownIn = (frame) => {
  const view = frame.getBoundingClientRect();
  return (box) => box.bottom > view.top && box.top < view.bottom;
};

/** Where each element with a data-key is now, and whether it can be seen inside [frame]. */
export function places(container, frame = container) {
  const seen = shownIn(frame);
  const found = new Map();
  for (const node of container?.querySelectorAll(":scope > [data-key]:not(.ghost)") ?? []) {
    const box = node.getBoundingClientRect();
    found.set(node.dataset.key, { node, box, seen: seen(box) });
  }
  return found;
}

/**
 * After the content changed: what stayed slides to its new place (also from, or to, a place out of view, so a long list
 * moves as a whole), what is new grows in, what left fades where it was.
 */
export function settle(container, before, frame = container) {
  if (!container || still()) return;
  const seen = shownIn(frame);
  const timing = { duration: 240, easing: "cubic-bezier(0.2, 0.8, 0.2, 1)" };
  const kept = new Set();
  for (const node of container.querySelectorAll(":scope > [data-key]:not(.ghost)")) {
    kept.add(node.dataset.key);
    const box = node.getBoundingClientRect();
    const was = before.get(node.dataset.key);
    const now = seen(box);
    if (!was) {
      if (now) node.animate([{ opacity: 0, scale: "0.92" }, { opacity: 1, scale: "1" }], timing);
    } else if ((was.seen || now) && (was.box.left !== box.left || was.box.top !== box.top)) {
      node.animate([{ translate: `${was.box.left - box.left}px ${was.box.top - box.top}px` }, { translate: "0px 0px" }], timing);
    }
  }
  const origin = container.getBoundingClientRect();
  for (const [key, { node, box, seen: wasSeen }] of before) {
    if (kept.has(key) || !wasSeen) continue;
    const ghost = node.cloneNode(true);
    ghost.classList.add("ghost");
    ghost.setAttribute("aria-hidden", "true");
    Object.assign(ghost.style, {
      left: `${box.left - origin.left + container.scrollLeft}px`,
      top: `${box.top - origin.top + container.scrollTop}px`,
      width: `${box.width}px`,
      height: `${box.height}px`,
    });
    container.append(ghost);
    ghost.animate([{ opacity: 1, scale: "1" }, { opacity: 0, scale: "0.9" }], { duration: 170, easing: "ease-out" }).finished.then(() => ghost.remove(), () => ghost.remove());
  }
}
