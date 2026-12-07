import { useId } from "react";
import { labelClasses } from "../Form/field-styles";

export interface SegmentedOption<T extends string> {
  value: T;
  label: string;
}

interface SegmentedControlProps<T extends string> {
  /** names the group (a `<legend>`) */
  label: string;
  options: readonly SegmentedOption<T>[];
  value: T;
  onChange: (value: T) => unknown;
}

/**
 * Pick one of a few options shown side by side (e.g. All / Active / Inactive). Native radio
 * buttons in a fieldset, so arrow keys move between options and screen readers announce
 * "radio, 2 of 3"; only the look is a segmented button bar.
 */
export default function SegmentedControl<T extends string>({
  label,
  options,
  value,
  onChange,
}: SegmentedControlProps<T>) {
  const name = useId();
  return (
    <fieldset className="flex min-w-0 flex-col gap-1.5">
      <legend className={`${labelClasses} mb-1.5`}>{label}</legend>
      <div className="border-field-line bg-surface inline-flex self-start rounded-lg border p-0.5">
        {options.map((option) => (
          <label key={option.value} className="relative">
            <input
              type="radio"
              name={name}
              value={option.value}
              checked={option.value === value}
              onChange={() => onChange(option.value)}
              className="peer sr-only"
            />
            <span className="text-body peer-checked:bg-accent peer-focus-visible:ring-accent/40 block cursor-pointer rounded-md px-3 py-1.5 text-sm font-medium transition-colors peer-checked:text-white peer-focus-visible:ring-2">
              {option.label}
            </span>
          </label>
        ))}
      </div>
    </fieldset>
  );
}
