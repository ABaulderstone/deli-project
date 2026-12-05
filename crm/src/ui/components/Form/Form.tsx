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
    <form
      className="flex flex-col gap-4"
      onSubmit={methods.handleSubmit(onSubmit)}
    >
      {children}
    </form>
  );
}
