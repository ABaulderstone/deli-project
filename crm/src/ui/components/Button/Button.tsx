import type { ComponentProps } from "react";

type ButtonVariant = "primary" | "secondary" | "danger" | "warning";

const variantClasses: Record<ButtonVariant, string> = {
  primary: "border-transparent bg-accent text-white hover:bg-accent/90",
  secondary: "border-accent/40 bg-accent/8 text-accent hover:bg-accent/15",
  danger: "border-transparent bg-red-500 text-white hover:bg-red-500/90",
  warning: "border-transparent bg-amber-600 text-white hover:bg-amber-600/90",
};

interface ButtonProps extends Omit<ComponentProps<"button">, "className"> {
  variant?: ButtonVariant;
}

export default function Button({
  variant = "primary",
  type = "button",
  ...rest
}: ButtonProps) {
  return (
    <button
      {...rest}
      type={type}
      className={`focus-visible:ring-accent/40 inline-flex items-center justify-center rounded-lg border px-4 py-2 text-sm font-medium transition-colors focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50 ${variantClasses[variant]}`}
    ></button>
  );
}
