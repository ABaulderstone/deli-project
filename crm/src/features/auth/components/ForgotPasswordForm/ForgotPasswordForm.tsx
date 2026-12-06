import { Controller, type UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import Switch from "../../../../ui/components/Switch/Switch";
import type { ForgotPasswordFormValues } from "./schema";

interface ForgotPasswordFormProps {
  methods: UseFormReturn<ForgotPasswordFormValues>;
  onSubmit: (values: ForgotPasswordFormValues) => unknown;
  submitting?: boolean;
}

export default function ForgotPasswordForm({
  methods,
  onSubmit,
  submitting = false,
}: ForgotPasswordFormProps) {
  const {
    register,
    control,
    formState: { errors },
  } = methods;

  return (
    <Form methods={methods} onSubmit={onSubmit}>
      {errors.root?.server && (
        <Alert variant="error">{errors.root.server.message}</Alert>
      )}
      <Input
        label="Email"
        type="email"
        autoComplete="username"
        error={errors.email?.message}
        {...register("email")}
      />
      <Controller
        control={control}
        name="useRecoveryEmail"
        render={({ field }) => (
          <Switch
            label="Send it to my recovery email instead"
            checked={field.value}
            onChange={field.onChange}
          />
        )}
      />
      <p className="-mt-2 text-xs">
        Only if you&rsquo;ve confirmed your recovery email. Otherwise the link
        goes to your sign-in email.
      </p>
      <Button type="submit" disabled={submitting}>
        {submitting ? "Sending…" : "Send reset link"}
      </Button>
    </Form>
  );
}
