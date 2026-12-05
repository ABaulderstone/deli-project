import { faSpinner } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";

type SpinnerSize = "sm" | "md" | "lg";

interface SpinnerProps {
  size?: SpinnerSize;
  label?: string;
}

const sizeClasses: Record<SpinnerSize, string> = {
  sm: "text-base",
  md: "text-2xl",
  lg: "text-4xl",
};

export default function Spinner({
  size = "md",
  label = "Loading",
}: SpinnerProps) {
  return (
    <span role="status" className="inline-flex items-center">
      <FontAwesomeIcon
        icon={faSpinner}
        className={`text-accent animate-spin ${sizeClasses[size]}`}
      />
      <span className="sr-only">{label}</span>
    </span>
  );
}
