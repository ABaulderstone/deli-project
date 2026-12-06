import { Link, type LinkProps } from "react-router";
import { buttonClasses, type ButtonVariant } from "../Button/button-styles";

interface ButtonLinkProps extends Omit<LinkProps, "className"> {
  variant?: ButtonVariant;
}

/**
 * Navigation that looks like a Button (e.g. "Add product"). It's a real link, so it can be
 * opened in a new tab and is announced as a link; use Button for actions.
 */
export default function ButtonLink({
  variant = "primary",
  ...rest
}: ButtonLinkProps) {
  return <Link {...rest} className={buttonClasses(variant)} />;
}
