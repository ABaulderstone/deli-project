import type { IconDefinition } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import type { ComponentProps } from "react";

type IconButtonVariant = "neutral" | "danger";

interface IconButtonProps extends Omit<
  ComponentProps<"button">,
  "className" | "children" | "aria-label"
> {
  icon: IconDefinition;
  // because there will be no visible label we need the screen reader to read something
  label: string;
  variant?: IconButtonVariant;
  iconClassName?: string;
}

const variantClasses: Record<IconButtonVariant, string> = {
  neutral: "hover:bg-accent/8 hover:text-accent focus-visible:ring-accent/40",
  danger: "hover:bg-red-50 hover:text-red-700 focus-visible:ring-red-500/40",
};

export default function IconButton({
  icon,
  label,
  variant = "neutral",
  iconClassName = "",
  type = "button",
  ...rest
}: IconButtonProps) {
  return (
    <button
      {...rest}
      type={type}
      aria-label={label}
      className={`text-body rounded-full p-2 transition-colors focus-visible:ring-2 focus-visible:outline-none disabled:cursor-not-allowed disabled:opacity-50 ${variantClasses[variant]}`}
    >
      <FontAwesomeIcon
        icon={icon}
        className={`block text-base ${iconClassName}`}
      />
    </button>
  );
}
