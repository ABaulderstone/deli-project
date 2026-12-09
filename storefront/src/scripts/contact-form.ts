import { SITE } from "../config/site";

/**
 * The contact form is a placeholder: it checks the fields (with the browser's own constraint
 * validation, shown inline and announced) and then says it isn't connected yet. Nothing is sent
 * anywhere. Replace `onValid` when enquiries are built (ideation: enquiries).
 */
const MESSAGES: Record<string, string> = {
  name: "Enter your name.",
  email: "Enter an email address we can reply to, like name@example.com.",
  message: "Write a message.",
};

type Field = HTMLInputElement | HTMLTextAreaElement;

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

function check(field: Field): boolean {
  const valid = field.checkValidity();
  const error = errorFor(field);
  error.textContent = valid
    ? ""
    : (MESSAGES[field.name] ?? field.validationMessage);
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

  form.addEventListener("submit", (event) => {
    event.preventDefault();
    const invalid = fields.filter((field) => !check(field));
    if (invalid.length > 0) {
      status.textContent = "";
      invalid[0].focus();
      return;
    }
    status.className =
      "rounded-lg border border-olive/30 bg-olive/10 px-4 py-3 text-heading";
    status.textContent =
      `Thanks! This form isn't connected yet, so your message hasn't been sent. ` +
      (SITE.email
        ? `Please email ${SITE.email} or call ${SITE.phone.display}.`
        : `Please call us on ${SITE.phone.display}.`);
  });
}
