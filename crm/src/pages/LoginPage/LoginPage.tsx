import { zodResolver } from "@hookform/resolvers/zod";
import { useForm } from "react-hook-form";
import { Link, Navigate, useNavigate, useSearchParams } from "react-router";
import AuthPageLayout from "../../features/auth/components/AuthPageLayout/AuthPageLayout";
import { authLinkClasses } from "../../features/auth/components/AuthPageLayout/auth-link-classes";
import LoginForm from "../../features/auth/components/LoginForm/LoginForm";
import {
  LOGIN_FIELDS,
  loginFormDefaults,
  loginFormSchema,
  type LoginFormValues,
} from "../../features/auth/components/LoginForm/schema";
import { useCurrentUser, useLogin } from "../../features/auth/hooks/auth-hooks";
import { safeNext } from "../../features/auth/utils/safe-next";
import { applyServerErrors } from "../../lib/form-errors";

export default function LoginPage() {
  const [params] = useSearchParams();
  const next = safeNext(params.get("next"));
  const { data: user } = useCurrentUser();
  const navigate = useNavigate();
  const login = useLogin();
  const methods = useForm<LoginFormValues>({
    resolver: zodResolver(loginFormSchema),
    defaultValues: loginFormDefaults,
  });

  // already signed in, or just signed in (useLogin refetches the current user)
  if (user) return <Navigate to={next} replace />;

  const onSubmit = (values: LoginFormValues) =>
    login.mutate(values, {
      // the maintainer has a second step; everyone else is now signed in (redirected above)
      onSuccess: ({ status }) => {
        const query = `?next=${encodeURIComponent(next)}`;
        if (status === "MFA_REQUIRED") navigate(`/login/two-factor${query}`);
        if (status === "MFA_SETUP_REQUIRED")
          navigate(`/login/two-factor/setup${query}`);
      },
      onError: (error) =>
        applyServerErrors(methods.setError, error, LOGIN_FIELDS),
    });

  return (
    <AuthPageLayout title="Sign in to Deli CRM">
      <LoginForm
        methods={methods}
        onSubmit={onSubmit}
        submitting={login.isPending}
      />
      <p className="mt-4 text-center">
        <Link to="/forgot-password" className={authLinkClasses}>
          Forgot your password?
        </Link>
      </p>
    </AuthPageLayout>
  );
}
