import type { ReactNode } from "react";
import type { FieldValues, UseFormReturn } from "react-hook-form";
interface FormProps<T extends FieldValues> {
  children: ReactNode;
  methods: UseFormReturn<T>;
  onSubmit: (data: T) => unknown;
}

export default function Form<T extends FieldValues>({
  children,
  methods,
  onSubmit,
}: FormProps<T>) {
  return (
    // noValidate: zod (via react-hook-form) is the one source of validation messages; the
    // browser's own bubbles (e.g. for type="email") would block submit and bypass our errors
    <form
      noValidate
      className="flex flex-col gap-4"
      onSubmit={methods.handleSubmit(onSubmit)}
    >
      {children}
    </form>
  );
}
