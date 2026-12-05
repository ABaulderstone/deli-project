import { useId, type ComponentProps } from "react";
import { errorClasses, fieldClasses, labelClasses } from "../field-styles";

interface SelectProps extends Omit<
  ComponentProps<"select">,
  "className" | "id"
> {
  label: string;
  error?: string;
}

export default function Select({
  children,
  label,
  error,
  ...rest
}: SelectProps) {
  const id = useId();
  const errorId = `${id}-error`;
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <label htmlFor={id} className={labelClasses}>
        {label}
      </label>
      <div className="relative">
        <select
          {...rest}
          id={id}
          aria-invalid={error ? true : undefined}
          aria-describedby={error ? errorId : undefined}
          className={fieldClasses(!!error)}
        >
          {children}
        </select>
      </div>
      {error && (
        <p id={errorId} className={errorClasses}>
          {error}
        </p>
      )}
    </div>
  );
}
