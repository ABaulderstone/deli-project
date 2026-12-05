import type { ReactNode } from "react";

interface AuthPageLayoutProps {
  title: string;
  children: ReactNode;
}

/** Centred card for the signed-out pages (sign in, forgot and reset password). No navigation. */
export default function AuthPageLayout({
  title,
  children,
}: AuthPageLayoutProps) {
  return (
    <div className="flex min-h-screen items-center justify-center px-4 py-8">
      <div className="border-line bg-surface shadow-card w-full max-w-sm rounded-xl border p-6">
        <h1 className="mb-5 text-xl font-semibold">{title}</h1>
        {children}
      </div>
    </div>
  );
}
