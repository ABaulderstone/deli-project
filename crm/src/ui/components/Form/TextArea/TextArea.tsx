import { useId, type ComponentProps } from "react";
import { errorClasses, fieldClasses, labelClasses } from "../field-styles";

interface TextAreaProps extends Omit<
  ComponentProps<"textarea">,
  "className" | "id"
> {
  label: string;
  error?: string;
}

export default function TextArea({
  label,
  error,
  rows = 4,
  ...rest
}: TextAreaProps) {
  const id = useId();
  const errorId = `${id}-error`;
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
        aria-describedby={error ? errorId : undefined}
        className={fieldClasses(!!error)}
      />
      {error && (
        <p id={errorId} className={errorClasses}>
          {error}
        </p>
      )}
    </div>
  );
}
