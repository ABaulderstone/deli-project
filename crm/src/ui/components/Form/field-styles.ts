const base =
  "bg-surface text-heading placeholder:text-body/60 w-full rounded-lg border px-3 py-2 text-sm transition-colors focus:ring-2 focus:outline-none disabled:cursor-not-allowed disabled:opacity-50";

const valid = "border-field-line focus:border-accent focus:ring-accent/40";

const invalid = "border-red-500 focus:border-red-500 focus:ring-red-500/30";

export const fieldClasses = (hasError: boolean) => {
  return `${base} ${hasError ? invalid : valid}`;
};

export const labelClasses = "text-heading text-sm font-medium";

export const errorClasses = "text-sm text-red-700";
