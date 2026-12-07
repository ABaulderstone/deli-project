/**
 * The header's two disclosures (the disclosure navigation pattern, not an ARIA menu): the mobile
 * "Menu" button, and the categories under "Products" on wider screens. Each toggle sets
 * aria-expanded and a data-open attribute that the CSS shows the list from. Escape closes and
 * returns focus to the toggle; clicking or tabbing away closes too.
 *
 * Without JavaScript the categories are still reachable: "Products" is a link to /products, which
 * links every category, and below md the menu button is the only thing that needs this.
 */
interface Disclosure {
  container: HTMLElement;
  toggle: HTMLButtonElement;
}

const isOpen = ({ toggle }: Disclosure) =>
  toggle.getAttribute("aria-expanded") === "true";

function setOpen({ container, toggle }: Disclosure, open: boolean) {
  toggle.setAttribute("aria-expanded", String(open));
  container.toggleAttribute("data-open", open);
}

function wire(disclosure: Disclosure) {
  const { container, toggle } = disclosure;
  toggle.addEventListener("click", () =>
    setOpen(disclosure, !isOpen(disclosure)),
  );
  container.addEventListener("keydown", (event) => {
    if (event.key !== "Escape" || !isOpen(disclosure)) return;
    event.stopPropagation(); // close the innermost open one only
    setOpen(disclosure, false);
    toggle.focus();
  });
  container.addEventListener("focusout", (event) => {
    const next = event.relatedTarget;
    if (next instanceof Node && !container.contains(next))
      setOpen(disclosure, false);
  });
  document.addEventListener("click", (event) => {
    if (event.target instanceof Node && !container.contains(event.target)) {
      setOpen(disclosure, false);
    }
  });
}

export function initSiteNav() {
  const nav = document.querySelector<HTMLElement>("[data-site-nav]");
  const menuToggle =
    nav?.querySelector<HTMLButtonElement>("[data-menu-toggle]");
  if (nav && menuToggle) wire({ container: nav, toggle: menuToggle });

  const submenu = document.querySelector<HTMLElement>("[data-submenu]");
  const submenuToggle = submenu?.querySelector<HTMLButtonElement>(
    "[data-submenu-toggle]",
  );
  if (submenu && submenuToggle)
    wire({ container: submenu, toggle: submenuToggle });
}
