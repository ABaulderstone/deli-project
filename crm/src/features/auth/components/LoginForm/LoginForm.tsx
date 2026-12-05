import type { UseFormReturn } from "react-hook-form";
import Alert from "../../../../ui/components/Alert/Alert";
import Button from "../../../../ui/components/Button/Button";
import Form from "../../../../ui/components/Form/Form";
import Input from "../../../../ui/components/Form/Input/Input";
import type { LoginFormValues } from "./schema";

interface LoginFormProps {
  methods: UseFormReturn<LoginFormValues>;
  onSubmit: (values: LoginFormValues) => unknown;
  submitting?: boolean;
}

export default function LoginForm({
  methods,
  onSubmit,
  submitting = false,
}: LoginFormProps) {
  const {
    register,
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
      <Input
        label="Password"
        type="password"
        autoComplete="current-password"
        error={errors.password?.message}
        {...register("password")}
      />
      <Button type="submit" disabled={submitting}>
        {submitting ? "Signing in…" : "Sign in"}
      </Button>
    </Form>
  );
}
