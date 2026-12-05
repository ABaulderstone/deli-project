import {
  faCircleExclamation,
  faCircleInfo,
  faTriangleExclamation,
  type IconDefinition,
} from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import type { ReactNode } from "react";

type AlertVariant = "error" | "warning" | "info";

interface VariantConfig {
  icon: IconDefinition;
  srPrefix: string;
  role: "alert" | "status";
  container: string;
  iconColor: string;
}

const variants: Record<AlertVariant, VariantConfig> = {
  error: {
    icon: faCircleExclamation,
    srPrefix: "Error: ",
    role: "alert",
    container: "border-red-200 bg-red-50 text-red-800",
    iconColor: "text-red-600",
  },
  warning: {
    icon: faTriangleExclamation,
    srPrefix: "Warning: ",
    container: "border-amber-200 bg-amber-50 text-amber-900",
    role: "status",
    iconColor: "text-amber-600",
  },
  info: {
    icon: faCircleInfo,
    srPrefix: "Info: ",
    role: "status",
    container: "border-sky-200 bg-sky-50 text-sky-900",
    iconColor: "text-sky-600",
  },
};

interface AlertProps {
  variant: AlertVariant;
  title?: string;
  children: ReactNode;
}

export default function Alert({ variant, title, children }: AlertProps) {
  const { icon, srPrefix, role, container, iconColor } = variants[variant];

  return (
    <div
      role={role}
      className={`flex gap-3 rounded-xl border p-4 text-sm ${container}`}
    >
      <FontAwesomeIcon
        icon={icon}
        className={`mt-0.5 shrink-0 text-base ${iconColor}`}
      />
      <div className="min-w-0">
        <span className="sr-only">{srPrefix}</span>
        {title && <p className="font-semibold">{title}</p>}
        <div>{children}</div>
      </div>
    </div>
  );
}
