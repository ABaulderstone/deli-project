import { faChevronDown } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useEffect, useId, useRef, useState } from "react";
import { labelClasses } from "../Form/field-styles";

export interface MultiSelectOption {
  value: string;
  label: string;
  /** a note after the label, e.g. "inactive" */
  hint?: string;
}

interface MultiSelectProps {
  label: string;
  options: MultiSelectOption[];
  /** values in the order they were picked */
  selected: string[];
  onChange: (selected: string[]) => unknown;
  /** the button's text when nothing is picked, e.g. "All categories" */
  placeholder: string;
  /** the button's text for 2+ picks, e.g. `(n) => \`${n} categories\`` */
  summary: (count: number) => string;
}

/**
 * Pick any number of options. A button opens a panel of checkboxes (a disclosure, not a listbox:
 * each checkbox is an ordinary form control, so keyboard and screen-reader behaviour is the
 * native one). Escape or a click outside closes it; Escape returns focus to the button.
 */
export default function MultiSelect({
  label,
  options,
  selected,
  onChange,
  placeholder,
  summary,
}: MultiSelectProps) {
  const [open, setOpen] = useState(false);
  const id = useId();
  const labelId = `${id}-label`;
  const panelId = `${id}-panel`;
  const rootRef = useRef<HTMLDivElement>(null);
  const buttonRef = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    if (!open) return;
    const onPointerDown = (event: PointerEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) setOpen(false);
    };
    document.addEventListener("pointerdown", onPointerDown);
    return () => document.removeEventListener("pointerdown", onPointerDown);
  }, [open]);

  const picked = options.filter((option) => selected.includes(option.value));
  const buttonText =
    picked.length === 0
      ? placeholder
      : picked.length === 1
        ? picked[0].label
        : summary(picked.length);

  const toggle = (value: string, checked: boolean) =>
    onChange(
      checked ? [...selected, value] : selected.filter((v) => v !== value),
    );

  return (
    <div
      ref={rootRef}
      className="relative flex min-w-0 flex-col gap-1.5"
      onKeyDown={(event) => {
        if (event.key === "Escape" && open) {
          event.stopPropagation();
          setOpen(false);
          buttonRef.current?.focus();
        }
      }}
    >
      <span id={labelId} className={labelClasses}>
        {label}
      </span>
      <button
        ref={buttonRef}
        type="button"
        aria-labelledby={`${labelId} ${id}-value`}
        aria-expanded={open}
        aria-controls={panelId}
        onClick={() => setOpen((o) => !o)}
        className="border-field-line bg-surface text-heading focus:border-accent focus:ring-accent/40 flex w-full items-center justify-between gap-2 rounded-lg border px-3 py-2 text-left text-sm focus:ring-2 focus:outline-none"
      >
        <span id={`${id}-value`} className="truncate">
          {buttonText}
        </span>
        <FontAwesomeIcon
          icon={faChevronDown}
          className="text-body text-xs"
          aria-hidden="true"
        />
      </button>
      {open && (
        <div
          id={panelId}
          className="border-line bg-surface absolute top-full z-20 mt-1 flex max-h-72 w-full min-w-56 flex-col rounded-lg border shadow-lg"
        >
          <fieldset className="overflow-y-auto p-2">
            <legend className="sr-only">{label}</legend>
            {options.length === 0 && (
              <p className="px-2 py-1.5 text-sm">Nothing to choose from.</p>
            )}
            {options.map((option) => (
              <label
                key={option.value}
                className="hover:bg-page flex cursor-pointer items-center gap-2 rounded px-2 py-1.5 text-sm"
              >
                <input
                  type="checkbox"
                  checked={selected.includes(option.value)}
                  onChange={(event) =>
                    toggle(option.value, event.target.checked)
                  }
                  className="accent-accent h-4 w-4"
                />
                <span className="text-heading">{option.label}</span>
                {option.hint && (
                  <>
                    {" "}
                    <span className="text-xs">({option.hint})</span>
                  </>
                )}
              </label>
            ))}
          </fieldset>
          {selected.length > 0 && (
            <div className="border-line border-t p-2">
              <button
                type="button"
                onClick={() => onChange([])}
                className="text-accent focus-visible:ring-accent/40 rounded px-2 py-1 text-sm font-medium hover:underline focus-visible:ring-2 focus-visible:outline-none"
              >
                Clear selection
              </button>
            </div>
          )}
        </div>
      )}
    </div>
  );
}
