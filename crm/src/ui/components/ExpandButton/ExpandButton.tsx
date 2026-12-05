import { faChevronDown } from "@fortawesome/free-solid-svg-icons";
import IconButton from "../IconButton/IconButton";

interface ExpandButtonProps {
  expanded: boolean;
  onClick: () => unknown;
  label: string;
  controls?: string;
}

export default function ExpandButton({
  expanded,
  onClick,
  label,
  controls,
}: ExpandButtonProps) {
  return (
    <IconButton
      onClick={onClick}
      icon={faChevronDown}
      label={label}
      aria-expanded={expanded}
      aria-controls={controls}
      iconClassName={`transition-transform motion-reduce:transition-none ${expanded ? "rotate-180" : ""}`}
    />
  );
}
