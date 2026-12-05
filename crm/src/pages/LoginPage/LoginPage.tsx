import Alert from "../../ui/components/Alert/Alert";

/** Outside the AppShell: no navigation until signed in. The form arrives with the API client. */
export default function LoginPage() {
  return (
    <div className="flex min-h-screen items-center justify-center px-4">
      <div className="border-line bg-surface shadow-card w-full max-w-sm rounded-xl border p-6">
        <h1 className="mb-4 text-xl font-semibold">Sign in to Deli CRM</h1>
        <Alert variant="info">Sign-in isn't available yet.</Alert>
      </div>
    </div>
  );
}
