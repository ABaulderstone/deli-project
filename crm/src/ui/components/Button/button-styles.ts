export type ButtonVariant = "primary" | "secondary" | "danger" | "warning";

const variantClasses: Record<ButtonVariant, string> = {
  primary: "border-transparent bg-accent text-white hover:bg-accent/90",
  secondary: "border-accent/40 bg-accent/8 text-accent hover:bg-accent/15",
  danger: "border-transparent bg-red-500 text-white hover:bg-red-500/90",
  warning: "border-transparent bg-amber-600 text-white hover:bg-amber-600/90",
};

export type ButtonSize = "md" | "lg";

const sizeClasses: Record<ButtonSize, string> = {
  md: "px-4 py-2 text-sm",
  // the page's main action, e.g. "Publish changes now"
  lg: "px-6 py-3 text-base",
};

/** Shared by Button and ButtonLink, so a link that looks like a button really matches. */
export const buttonClasses = (
  variant: ButtonVariant,
  size: ButtonSize = "md",
) =>
  `focus-visible:ring-accent/40 inline-flex items-center justify-center rounded-lg border font-medium transition-colors focus-visible:ring-2 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50 ${sizeClasses[size]} ${variantClasses[variant]}`;
