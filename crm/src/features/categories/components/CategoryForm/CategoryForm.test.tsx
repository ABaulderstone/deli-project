import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import CategoryForm from "./CategoryForm";
import {
  categoryFormDefaults,
  categoryFormSchema,
  type CategoryFormValues,
} from "./schema";

function FormWrapper({
  mode,
  defaults = categoryFormDefaults,
  onSubmit,
  onCancel,
}: {
  mode: "create" | "edit";
  defaults?: CategoryFormValues;
  onSubmit: (values: CategoryFormValues) => unknown;
  onCancel: () => unknown;
}) {
  const methods = useForm<CategoryFormValues>({
    resolver: zodResolver(categoryFormSchema),
    defaultValues: defaults,
  });
  return (
    <CategoryForm
      methods={methods}
      mode={mode}
      onSubmit={onSubmit}
      onCancel={onCancel}
    />
  );
}

function renderForm(mode: "create" | "edit", defaults?: CategoryFormValues) {
  const onSubmit = vi.fn();
  const onCancel = vi.fn();
  render(
    <FormWrapper
      mode={mode}
      defaults={defaults}
      onSubmit={onSubmit}
      onCancel={onCancel}
    />,
  );
  return { onSubmit, onCancel, user: userEvent.setup() };
}

describe("CategoryForm", () => {
  describe("create", () => {
    it("shows only name and slug", () => {
      renderForm("create");

      expect(screen.getByLabelText("Name")).toBeInTheDocument();
      expect(screen.getByLabelText("Slug")).toBeInTheDocument();
      expect(screen.queryByLabelText("Sort order")).not.toBeInTheDocument();
      expect(
        screen.queryByRole("switch", { name: "Active" }),
      ).not.toBeInTheDocument();
    });

    it("previews the generated slug while the slug field is blank", async () => {
      const { user } = renderForm("create");

      await user.type(screen.getByLabelText("Name"), "Olives & Antipasti");

      expect(screen.getByLabelText("Slug")).toHaveAccessibleDescription(
        'Will be "olives-antipasti" (a number is added if it\'s taken).',
      );
    });

    it("requires a name", async () => {
      const { user, onSubmit } = renderForm("create");

      await user.click(screen.getByRole("button", { name: "Save" }));

      expect(await screen.findByText("Name is required")).toBeInTheDocument();
      expect(onSubmit).not.toHaveBeenCalled();
    });

    it("submits the trimmed values", async () => {
      const { user, onSubmit } = renderForm("create");

      await user.type(screen.getByLabelText("Name"), "  Cheese ");
      await user.type(screen.getByLabelText("Slug"), "fine-cheese");
      await user.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit.mock.calls[0][0]).toMatchObject({
        name: "Cheese",
        slug: "fine-cheese",
      });
    });

    it("cancels without submitting", async () => {
      const { user, onSubmit, onCancel } = renderForm("create");

      await user.click(screen.getByRole("button", { name: "Cancel" }));

      expect(onCancel).toHaveBeenCalledOnce();
      expect(onSubmit).not.toHaveBeenCalled();
    });
  });

  describe("edit", () => {
    const existing: CategoryFormValues = {
      name: "Cheese",
      slug: "cheese",
      sortOrder: "2",
      active: true,
    };

    it("shows every field, filled in", () => {
      renderForm("edit", existing);

      expect(screen.getByLabelText("Name")).toHaveValue("Cheese");
      expect(screen.getByLabelText("Slug")).toHaveValue("cheese");
      expect(screen.getByLabelText("Sort order")).toHaveValue("2");
      expect(screen.getByRole("switch", { name: "Active" })).toBeChecked();
    });

    it("explains how sort order works", () => {
      renderForm("edit", existing);

      expect(screen.getByLabelText("Sort order")).toHaveAccessibleDescription(
        "Lower numbers come first. Categories with the same number are sorted by name.",
      );
    });

    it("explains that clearing the slug regenerates it", async () => {
      const { user } = renderForm("edit", existing);

      await user.clear(screen.getByLabelText("Slug"));

      expect(screen.getByLabelText("Slug")).toHaveAccessibleDescription(
        'Will be regenerated as "cheese" (a number is added if it\'s taken).',
      );
    });

    it.each(["-1", "1.5", "two", ""])(
      "rejects a sort order of %j",
      async (value) => {
        const { user, onSubmit } = renderForm("edit", existing);

        await user.clear(screen.getByLabelText("Sort order"));
        if (value) await user.type(screen.getByLabelText("Sort order"), value);
        await user.click(screen.getByRole("button", { name: "Save" }));

        expect(
          await screen.findByText("Use a whole number, 0 or more"),
        ).toBeInTheDocument();
        expect(onSubmit).not.toHaveBeenCalled();
      },
    );

    it("submits changes, including switching it off", async () => {
      const { user, onSubmit } = renderForm("edit", existing);

      await user.clear(screen.getByLabelText("Sort order"));
      await user.type(screen.getByLabelText("Sort order"), "5");
      await user.click(screen.getByRole("switch", { name: "Active" }));
      await user.click(screen.getByRole("button", { name: "Save" }));

      expect(onSubmit.mock.calls[0][0]).toEqual({
        name: "Cheese",
        slug: "cheese",
        sortOrder: "5",
        active: false,
      });
    });
  });
});
