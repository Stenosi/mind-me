// The thumb of a scroll bar is a pill; near an end of the list the side that reaches it squares off, a little more the
// closer it gets, and is square when it touches (motion.css draws the thumb with the two radii set here).

const REACH = 28; // px from an end over which the corners go from round to square
const ROUND = 7; // half the width of the thumb: a full pill

function follow(element) {
  const room = element.scrollHeight - element.clientHeight;
  if (room <= 0) return;
  const toTop = element.scrollTop;
  const toBottom = room - toTop;
  element.style.setProperty("--sb-top", `${ROUND * Math.max(0, Math.min(1, toTop / REACH))}px`);
  element.style.setProperty("--sb-bottom", `${ROUND * Math.max(0, Math.min(1, toBottom / REACH))}px`);
}

/** Scrolling does not bubble, so it is heard on the way down, from every list of the page at once. */
export function watchScrollbars() {
  document.addEventListener("scroll", (event) => event.target instanceof Element && follow(event.target), { capture: true, passive: true });
}
