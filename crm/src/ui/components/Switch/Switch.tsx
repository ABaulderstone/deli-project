interface SwitchProps {
  checked: boolean;
  onChange: (checked: boolean) => unknown;
  label: string;
  disabled?: boolean;
  variant?: "inline" | "stacked";
}

export default function Switch({
  checked,
  onChange,
  label,
  disabled = false,
  variant = "inline",
}: SwitchProps) {
  return (
    <label
      className={`flex gap-3 ${variant === "inline" ? "flex-row items-center" : "flex-col items-start"}`}
    >
      <span className="text-heading text-sm font-medium">{label}</span>
      <span className="relative inline-flex shrink-0 items-center">
        <input
          type="checkbox"
          role="switch"
          checked={checked}
          onChange={(e) => onChange(e.target.checked)}
          disabled={disabled}
          className="peer sr-only"
        />
        {/* background */}
        <span className="bg-field-line peer-checked:bg-accent peer-focus-visible:outline-accent h-6 w-11 rounded-full transition-colors duration-200 peer-focus-visible:outline-2 peer-focus-visible:outline-offset-2 peer-disabled:opacity-50" />

        {/* Moving circle */}
        <span className="bg-surface pointer-events-none absolute top-0.5 left-0.5 h-5 w-5 rounded-full shadow-sm transition-transform duration-200 ease-in-out peer-checked:translate-x-5" />
      </span>
    </label>
  );
}
