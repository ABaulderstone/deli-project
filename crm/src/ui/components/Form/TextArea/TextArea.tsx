import { useId, type ComponentProps } from "react";
import { errorClasses, fieldClasses, labelClasses } from "../field-styles";

interface TextAreaProps extends Omit<
  ComponentProps<"textarea">,
  "className" | "id"
> {
  label: string;
  error?: string;
  /** helper text under the field, announced with it (aria-describedby) */
  hint?: string;
}

export default function TextArea({
  label,
  error,
  hint,
  rows = 4,
  ...rest
}: TextAreaProps) {
  const id = useId();
  const errorId = `${id}-error`;
  const hintId = `${id}-hint`;
  const describedBy =
    [hint && hintId, error && errorId].filter(Boolean).join(" ") || undefined;
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <label htmlFor={id} className={labelClasses}>
        {label}
      </label>
      <textarea
        {...rest}
        id={id}
        rows={rows}
        aria-invalid={error ? true : undefined}
        aria-describedby={describedBy}
        className={fieldClasses(!!error)}
      />
      {hint && (
        <p id={hintId} className="text-xs">
          {hint}
        </p>
      )}
      {error && (
        <p id={errorId} className={errorClasses}>
          {error}
        </p>
      )}
    </div>
  );
}
