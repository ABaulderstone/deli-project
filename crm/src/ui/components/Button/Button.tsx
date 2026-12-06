import type { ComponentProps } from "react";
import { buttonClasses, type ButtonVariant } from "./button-styles";

interface ButtonProps extends Omit<ComponentProps<"button">, "className"> {
  variant?: ButtonVariant;
}

export default function Button({
  variant = "primary",
  type = "button",
  ...rest
}: ButtonProps) {
  return <button {...rest} type={type} className={buttonClasses(variant)} />;
}
