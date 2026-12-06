import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import type { TwoFactorCodeMode, TwoFactorCodeValues } from "./schema";

interface TwoFactorCodeFormProps {
  methods: UseFormReturn<TwoFactorCodeValues>;
  onSubmit: (values: TwoFactorCodeValues) => unknown;
  submitting?: boolean;
  mode: TwoFactorCodeMode;
  submitLabel: string;
  submittingLabel: string;
}

/** One code field (app code or recovery code), with the dev-only hint about the fixed code. */
export default function TwoFactorCodeForm({
  methods,
  onSubmit,
  submitting = false,
  mode,
  submitLabel,
  submittingLabel,
}: TwoFactorCodeFormProps) {
  const {
    register,
    formState: { errors },
  } = methods;
  const app = mode === "app";

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        key={mode}
        label={app ? "Code from your authenticator app" : "Recovery code"}
        inputMode={app ? "numeric" : "text"}
        autoComplete={app ? "one-time-code" : "off"}
        autoCapitalize="off"
        spellCheck={false}
        autoFocus
        hint={
          // compiled out of production builds (staging and prod need a real code)
          import.meta.env.DEV && app
            ? "Dev: the backend's dev profile also accepts 000000."
            : undefined
        }
        error={errors.code?.message}
        {...register("code")}
      />
      <Button type="submit" disabled={submitting}>
        {submitting ? submittingLabel : submitLabel}
      </Button>
    </Form>
  );
}
