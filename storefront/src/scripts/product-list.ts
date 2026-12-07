import {
  applyListParams,
  describeResult,
  pageWindow,
  parseListParams,
  toSearchParams,
  type ListItem,
  type ListParams,
} from "../lib/product-list";

/**
 * Turns the server-rendered product grid on /products into a searchable, filterable, sortable,
 * paged list. The URL is the only state (see lib/product-list.ts): every change writes it, and
 * back/forward re-read it. Cards are moved and hidden in place, never re-rendered.
 *
 * History: typing in the search box replaces the current entry (one entry per search, not per
 * key); category, sort and page changes push one, so Back undoes them.
 */
const SEARCH_DEBOUNCE_MS = 250;

interface Card extends ListItem {
  element: HTMLElement;
}

type HistoryMode = "push" | "replace";

export function initProductList() {
  const form = document.querySelector<HTMLFormElement>(
    "[data-product-filters]",
  );
  const grid = document.querySelector<HTMLElement>("[data-product-grid]");
  if (!form || !grid) return;

  const summary = document.querySelector<HTMLElement>("[data-result-summary]")!;
  const empty = document.querySelector<HTMLElement>("[data-empty]")!;
  const pagination = document.querySelector<HTMLElement>("[data-pagination]")!;
  const clearButtons = document.querySelectorAll<HTMLButtonElement>(
    "[data-clear-filters]",
  );
  const search = form.querySelector<HTMLInputElement>('input[name="q"]')!;
  const sort = form.querySelector<HTMLSelectElement>('select[name="sort"]')!;
  const checkboxes = [
    ...form.querySelectorAll<HTMLInputElement>('input[name="category"]'),
  ];
  const knownCategories = checkboxes.map((checkbox) => checkbox.value);

  const cards: Card[] = [
    ...grid.querySelectorAll<HTMLElement>("[data-product]"),
  ].map((element) => ({
    element,
    name: element.dataset.name ?? "",
    categorySlug: element.dataset.category ?? "",
    searchText: element.dataset.search ?? "",
    position: Number(element.dataset.position),
  }));

  const readUrl = () =>
    parseListParams(new URLSearchParams(location.search), knownCategories);

  const readForm = (): ListParams => ({
    q: search.value.trim(),
    categories: checkboxes
      .filter((checkbox) => checkbox.checked)
      .map((c) => c.value),
    sort: sort.value as ListParams["sort"],
    page: 1, // any filter change starts again from the first page
  });

  const writeForm = (params: ListParams) => {
    if (search.value.trim() !== params.q) search.value = params.q;
    sort.value = params.sort;
    for (const checkbox of checkboxes) {
      checkbox.checked = params.categories.includes(checkbox.value);
    }
  };

  const hrefFor = (params: ListParams) => {
    const query = toSearchParams(params).toString();
    return query ? `${location.pathname}?${query}` : location.pathname;
  };

  const setUrl = (params: ListParams, mode: HistoryMode) => {
    const href = hrefFor(params);
    if (href === location.pathname + location.search) return;
    if (mode === "push") history.pushState(null, "", href);
    else history.replaceState(null, "", href);
  };

  function render(params: ListParams) {
    const result = applyListParams(cards, params);
    for (const card of cards) card.element.hidden = true;
    for (const card of result.items) {
      grid!.append(card.element); // appending in order is the sort
      card.element.hidden = false;
    }
    summary.textContent = describeResult(result);
    empty.hidden = result.total > 0;
    const filtered = params.q !== "" || params.categories.length > 0;
    for (const button of clearButtons) {
      if (!button.closest("[data-empty]")) button.hidden = !filtered;
    }
    renderPagination({ ...params, page: result.page }, result.totalPages);
    // a page past the end shows the last page; make the URL say so
    if (result.page !== params.page)
      setUrl({ ...params, page: result.page }, "replace");
  }

  function renderPagination(params: ListParams, totalPages: number) {
    pagination.hidden = totalPages <= 1;
    pagination.replaceChildren();
    if (totalPages <= 1) return;

    const list = document.createElement("ul");
    list.className = "flex flex-wrap items-center justify-center gap-1";
    const item = (child: Node) => {
      const li = document.createElement("li");
      li.append(child);
      list.append(li);
    };
    const base =
      "inline-flex min-w-10 items-center justify-center rounded-full px-3 py-2";
    const link = (page: number, text: string, label?: string) => {
      const a = document.createElement("a");
      a.href = hrefFor({ ...params, page });
      a.textContent = text;
      a.dataset.page = String(page);
      a.className = `${base} text-heading hover:bg-muted`;
      if (label) a.setAttribute("aria-label", label);
      return a;
    };
    const inert = (text: string, className: string) => {
      const span = document.createElement("span");
      span.textContent = text;
      span.className = `${base} ${className}`;
      return span;
    };

    item(
      params.page > 1
        ? link(params.page - 1, "Previous", "Previous page")
        : inert("Previous", "text-body/50"),
    );
    for (const page of pageWindow(params.page, totalPages)) {
      if (page === null) {
        item(inert("…", "text-body/60"));
      } else if (page === params.page) {
        const current = link(page, String(page), `Page ${page}`);
        current.setAttribute("aria-current", "page");
        current.className = `${base} bg-accent font-semibold text-white`;
        item(current);
      } else {
        item(link(page, String(page), `Page ${page}`));
      }
    }
    item(
      params.page < totalPages
        ? link(params.page + 1, "Next", "Next page")
        : inert("Next", "text-body/50"),
    );
    pagination.append(list);
  }

  const applyForm = (mode: HistoryMode) => {
    const params = readForm();
    setUrl(params, mode);
    render(params);
  };

  let searchTimer: ReturnType<typeof setTimeout> | undefined;
  search.addEventListener("input", () => {
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => applyForm("replace"), SEARCH_DEBOUNCE_MS);
  });
  form.addEventListener("submit", (event) => {
    event.preventDefault(); // Enter in the search box: search now
    clearTimeout(searchTimer);
    applyForm("replace");
  });
  sort.addEventListener("change", () => applyForm("push"));
  for (const checkbox of checkboxes) {
    checkbox.addEventListener("change", () => applyForm("push"));
  }
  for (const button of clearButtons) {
    button.addEventListener("click", () => {
      clearTimeout(searchTimer);
      const params: ListParams = { ...readForm(), q: "", categories: [] };
      writeForm(params);
      setUrl(params, "push");
      render(params);
      search.focus();
    });
  }

  pagination.addEventListener("click", (event) => {
    const link = (event.target as Element).closest<HTMLAnchorElement>(
      "a[data-page]",
    );
    // let modified clicks (new tab, etc.) through: the href is a real URL for that page
    if (
      !link ||
      event.metaKey ||
      event.ctrlKey ||
      event.shiftKey ||
      event.altKey
    )
      return;
    event.preventDefault();
    const params = { ...readUrl(), page: Number(link.dataset.page) };
    setUrl(params, "push");
    render(params);
    // start the new page from the top, with focus on its first product
    summary.scrollIntoView({ block: "start" });
    grid
      .querySelector<HTMLAnchorElement>("[data-product]:not([hidden]) a")
      ?.focus({
        preventScroll: true,
      });
  });

  window.addEventListener("popstate", () => {
    clearTimeout(searchTimer);
    const params = readUrl();
    writeForm(params);
    render(params);
  });

  const initial = readUrl();
  writeForm(initial);
  render(initial);
  form.hidden = false;
}
