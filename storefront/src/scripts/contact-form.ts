import { SITE } from "../config/site";

/**
 * The contact form checks the fields (with the browser's own constraint validation, shown inline
 * and announced), then posts them as JSON to `data-endpoint`: `/api/enquiries`, the storefront's own
 * function (storefront/api), never the API. Field errors from the function are shown on their
 * fields the same way. Without `data-endpoint` (a deploy with no Turnstile key yet) it only says
 * it isn't connected, and nothing is sent.
 */
const MESSAGES: Record<string, string> = {
  name: "Enter your name.",
  email: "Enter an email address we can reply to, like name@example.com.",
  message: "Write a message.",
};

type Field = HTMLInputElement | HTMLTextAreaElement;

declare global {
  interface Window {
    turnstile?: { reset: (widget?: string | HTMLElement) => void };
  }
}

const TURNSTILE_FIELD = "cf-turnstile-response";

function errorFor(field: Field): HTMLElement {
  const id = `${field.id}-error`;
  let error = document.getElementById(id);
  if (!error) {
    error = document.createElement("p");
    error.id = id;
    error.className = "mt-1 text-sm text-accent";
    field.insertAdjacentElement("afterend", error);
  }
  return error;
}

function check(field: Field, serverError?: string): boolean {
  const valid = !serverError && field.checkValidity();
  const error = errorFor(field);
  error.textContent = valid
    ? ""
    : (serverError ?? MESSAGES[field.name] ?? field.validationMessage);
  field.toggleAttribute("aria-invalid", !valid);
  if (valid) field.removeAttribute("aria-describedby");
  else field.setAttribute("aria-describedby", error.id);
  return valid;
}

export function initContactForm() {
  const form = document.querySelector<HTMLFormElement>("[data-contact-form]");
  if (!form) return;
  const status = form.querySelector<HTMLElement>("[data-form-status]")!;
  const submit = form.querySelector<HTMLButtonElement>("[data-submit]")!;
  const fields = [...form.querySelectorAll<Field>("input, textarea")];
  submit.disabled = false;

  // once a field has been marked wrong, re-check it as it's corrected
  for (const field of fields) {
    field.addEventListener("input", () => {
      if (field.hasAttribute("aria-invalid")) check(field);
    });
  }

  const endpoint = form.dataset.endpoint;
  const fallback = SITE.email
    ? `Please email ${SITE.email} or call ${SITE.phone.display}.`
    : `Please call us on ${SITE.phone.display}.`;

  function show(kind: "ok" | "error", text: string) {
    status.className =
      kind === "ok"
        ? "rounded-lg border border-olive/30 bg-olive/10 px-4 py-3 text-heading"
        : "rounded-lg border border-accent/30 bg-accent/10 px-4 py-3 text-heading";
    status.textContent = text;
  }

  form.addEventListener("submit", async (event) => {
    event.preventDefault();
    const invalid = fields.filter((field) => !check(field));
    if (invalid.length > 0) {
      status.textContent = "";
      invalid[0].focus();
      return;
    }
    if (!endpoint) {
      show(
        "ok",
        `Thanks! This form isn't connected yet, so your message hasn't been sent. ${fallback}`,
      );
      return;
    }

    const body: Record<string, FormDataEntryValue> = {
      ...Object.fromEntries(new FormData(form)),
      page: location.pathname,
    };
    if (!body[TURNSTILE_FIELD]) {
      show(
        "error",
        "Please wait a moment for the spam check to finish, then send again.",
      );
      return;
    }

    submit.disabled = true;
    submit.textContent = "Sending…";
    status.textContent = "";
    try {
      const response = await fetch(endpoint, {
        method: "POST",
        headers: { "content-type": "application/json" },
        body: JSON.stringify(body),
      });
      if (response.ok) {
        form.reset();
        show(
          "ok",
          "Thanks, your message has been sent. We'll be in touch soon.",
        );
        return;
      }
      const problem = (await response.json().catch(() => null)) as {
        detail?: string;
        errors?: Record<string, string[]>;
      } | null;
      const errors = problem?.errors ?? {};
      const wrong = fields.filter((field) => errors[field.name]?.length);
      for (const field of wrong) check(field, errors[field.name][0]);
      if (wrong.length > 0) {
        status.textContent = "";
        wrong[0].focus();
      } else {
        show(
          "error",
          (problem?.detail ?? "Your message couldn't be sent.") +
            (response.status >= 500 ? "" : ` ${fallback}`),
        );
      }
    } catch {
      show("error", `Your message couldn't be sent. ${fallback}`);
    } finally {
      submit.disabled = false;
      submit.textContent = "Send message";
      // a Turnstile token works once: get a fresh one for the next try
      window.turnstile?.reset();
    }
  });
}
