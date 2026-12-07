/**
 * Keeps the product page's option radios and the URL's #hash in step:
 * - on load (and on hashchange, e.g. a link to #1-kg), a hash naming a variant selects it;
 *   an unknown hash is left alone and the first option stays selected
 * - choosing an option shows its panel and writes #slug with replaceState, so it can be copied
 *   and shared without each click adding a history entry
 */
export function initVariantPicker() {
  const picker = document.querySelector<HTMLElement>("[data-variant-picker]");
  if (!picker) return;
  const radios = [
    ...picker.querySelectorAll<HTMLInputElement>('input[name="variant"]'),
  ];
  const panels = [
    ...picker.querySelectorAll<HTMLElement>("[data-variant-panel]"),
  ];

  const show = (slug: string) => {
    for (const panel of panels)
      panel.hidden = panel.dataset.variantPanel !== slug;
  };

  const selectFromHash = () => {
    const slug = decodeURIComponent(location.hash.slice(1));
    const radio = radios.find((candidate) => candidate.value === slug);
    if (!radio) return;
    radio.checked = true;
    show(slug);
  };

  for (const radio of radios) {
    radio.addEventListener("change", () => {
      if (!radio.checked) return;
      show(radio.value);
      history.replaceState(history.state, "", `#${radio.value}`);
    });
  }
  window.addEventListener("hashchange", selectFromHash);

  // the browser may have restored a different radio (back/forward cache); trust the form, then the hash
  const checked = radios.find((radio) => radio.checked);
  if (checked) show(checked.value);
  selectFromHash();
}
