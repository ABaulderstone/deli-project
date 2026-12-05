import { useId, type ComponentProps } from "react";
import { errorClasses, fieldClasses, labelClasses } from "../field-styles";

interface InputProps extends Omit<ComponentProps<"input">, "className" | "id"> {
  label: string;
  error?: string;
}

export default function Input({ label, error, ...rest }: InputProps) {
  const id = useId();
  const errorId = `${id}-error`;
  return (
    <div className="flex min-w-0 flex-col gap-1.5">
      <label htmlFor={id} className={labelClasses}>
        {label}
      </label>
      <input
        {...rest}
        id={id}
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
