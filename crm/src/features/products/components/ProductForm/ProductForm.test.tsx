import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import type { Category } from "../../../categories/types";
import ProductForm from "./ProductForm";
import {
  productFormDefaults,
  productFormSchema,
  type ProductFormValues,
} from "./schema";

const category = (id: string, name: string, active = true): Category => ({
  id,
  name,
  slug: name.toLowerCase(),
  sortOrder: 0,
  active,
  createdAt: "2026-12-01T09:00:00Z",
});
const categories = [
  category("c-cheese", "Cheese"),
  category("c-olives", "Olives", false),
];

function FormWrapper({
  onSubmit,
}: {
  onSubmit: (values: ProductFormValues) => unknown;
}) {
  const methods = useForm<ProductFormValues>({
    resolver: zodResolver(productFormSchema),
    defaultValues: productFormDefaults,
  });
  return (
    <ProductForm
      methods={methods}
      categories={categories}
      onSubmit={onSubmit}
      onCancel={() => {}}
    />
  );
}

function renderForm() {
  const onSubmit = vi.fn();
  const user = userEvent.setup();
  render(<FormWrapper onSubmit={onSubmit} />);
  return { onSubmit, user };
}

const variant = (n: number) =>
  screen.getByRole("group", { name: `Variant ${n}` });
const toggle = () =>
  screen.getByRole("switch", { name: "Comes in more than one size" });

async function fillBasics(user: ReturnType<typeof userEvent.setup>) {
  await user.type(screen.getByLabelText("Name"), "Brie");
  await user.selectOptions(screen.getByLabelText("Category"), "c-cheese");
}

describe("ProductForm", () => {
  it("previews the slug generated from the name", async () => {
    const { user } = renderForm();

    await user.type(screen.getByLabelText("Name"), "Brie de Meaux");

    expect(screen.getByLabelText("Slug")).toHaveAccessibleDescription(
      /Will be "brie-de-meaux"/,
    );
  });

  it("labels inactive categories in the select", () => {
    renderForm();

    expect(
      screen.getByRole("option", { name: "Olives (inactive)" }),
    ).toBeInTheDocument();
  });

  it("starts with a single variant edited inline, without a label", () => {
    renderForm();

    expect(toggle()).not.toBeChecked();
    expect(screen.getByLabelText("Price")).toBeInTheDocument();
    expect(screen.queryByLabelText("Label")).not.toBeInTheDocument();
    expect(screen.queryByRole("group")).not.toBeInTheDocument();
  });

  it("submits the values, tidying money on blur", async () => {
    const { user, onSubmit } = renderForm();
    await fillBasics(user);

    await user.type(screen.getByLabelText("Price"), "12.5");
    await user.tab();
    expect(screen.getByLabelText("Price")).toHaveValue("12.50");
    await user.click(screen.getByRole("button", { name: "Save product" }));

    expect(onSubmit).toHaveBeenCalledOnce();
    expect(onSubmit.mock.calls[0][0]).toMatchObject({
      name: "Brie",
      categoryId: "c-cheese",
      hasVariants: false,
      variants: [{ price: "12.50", wholesalePrice: "" }],
    });
  });

  it("shows validation errors, with a summary, and doesn't submit", async () => {
    const { user, onSubmit } = renderForm();

    await user.type(screen.getByLabelText("Size"), "250");
    await user.click(screen.getByRole("button", { name: "Save product" }));

    expect(await screen.findByText(/Some fields need attention/)).toBeVisible();
    expect(screen.getByLabelText("Name")).toHaveAccessibleDescription(
      "Name is required",
    );
    expect(screen.getByLabelText("Category")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
    expect(screen.getByLabelText("Unit")).toHaveAccessibleDescription(
      "Choose a unit for this size",
    );
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("shows the margin, and warns (without blocking) when wholesale is at or above retail", async () => {
    const { user, onSubmit } = renderForm();
    await fillBasics(user);

    await user.type(screen.getByLabelText("Price"), "10");
    await user.type(screen.getByLabelText("Wholesale price"), "6");
    expect(
      screen.getByLabelText("Wholesale price"),
    ).toHaveAccessibleDescription("Margin 40%");

    await user.clear(screen.getByLabelText("Wholesale price"));
    await user.type(screen.getByLabelText("Wholesale price"), "12");
    expect(
      screen.getByLabelText("Wholesale price"),
    ).toHaveAccessibleDescription(
      /Wholesale is at or above retail \(margin -20%\)/,
    );

    await user.click(screen.getByRole("button", { name: "Save product" }));
    expect(onSubmit).toHaveBeenCalledOnce();
  });

  describe("with several variants", () => {
    it("turns the single variant into the first labelled row", async () => {
      const { user } = renderForm();
      await user.type(screen.getByLabelText("Price"), "5.00");

      await user.click(toggle());

      expect(within(variant(1)).getByLabelText("Price")).toHaveValue("5.00");
      expect(within(variant(1)).getByLabelText("Label")).toBeInTheDocument();
    });

    it("adds a row and focuses its label", async () => {
      const { user } = renderForm();
      await user.click(toggle());

      await user.click(screen.getByRole("button", { name: "Add variant" }));

      expect(within(variant(2)).getByLabelText("Label")).toHaveFocus();
    });

    it("can't remove the last row, or switch back while there are several", async () => {
      const { user } = renderForm();
      await user.click(toggle());
      expect(
        screen.getByRole("button", { name: "Remove variant 1" }),
      ).toBeDisabled();
      expect(toggle()).toBeEnabled();

      await user.click(screen.getByRole("button", { name: "Add variant" }));

      expect(toggle()).toBeDisabled();
      expect(
        screen.getByText(/Remove the extra variants to switch back/),
      ).toBeInTheDocument();
    });

    it("removes a row with an undo that puts it back where it was", async () => {
      const { user } = renderForm();
      await user.click(toggle());
      await user.type(within(variant(1)).getByLabelText("Label"), "Small");
      await user.click(screen.getByRole("button", { name: "Add variant" }));
      await user.type(within(variant(2)).getByLabelText("Label"), "Large");

      await user.click(
        screen.getByRole("button", { name: "Remove variant 1" }),
      );
      expect(within(variant(1)).getByLabelText("Label")).toHaveValue("Large");
      expect(screen.getByRole("status")).toHaveTextContent('Removed "Small".');

      await user.click(screen.getByRole("button", { name: "Undo" }));
      expect(within(variant(1)).getByLabelText("Label")).toHaveValue("Small");
      expect(within(variant(2)).getByLabelText("Label")).toHaveValue("Large");
    });

    it("reorders rows", async () => {
      const { user } = renderForm();
      await user.click(toggle());
      await user.type(within(variant(1)).getByLabelText("Label"), "Small");
      await user.click(screen.getByRole("button", { name: "Add variant" }));
      await user.type(within(variant(2)).getByLabelText("Label"), "Large");

      await user.click(
        screen.getByRole("button", { name: "Move variant 2 up" }),
      );

      expect(within(variant(1)).getByLabelText("Label")).toHaveValue("Large");
      expect(
        screen.getByRole("button", { name: "Move variant 1 up" }),
      ).toBeDisabled();
    });

    it("flags a repeated label on the repeat", async () => {
      const { user, onSubmit } = renderForm();
      await fillBasics(user);
      await user.click(toggle());
      await user.type(within(variant(1)).getByLabelText("Label"), "Large");
      await user.click(screen.getByRole("button", { name: "Add variant" }));
      await user.type(within(variant(2)).getByLabelText("Label"), "LARGE");

      await user.click(screen.getByRole("button", { name: "Save product" }));

      expect(
        within(variant(2)).getByLabelText("Label"),
      ).toHaveAccessibleDescription("Same label as variant 1");
      expect(onSubmit).not.toHaveBeenCalled();
    });

    it("doesn't submit when Enter is pressed in a variant field", async () => {
      const { user, onSubmit } = renderForm();
      await fillBasics(user);
      await user.click(toggle());

      await user.type(
        within(variant(1)).getByLabelText("Label"),
        "Small{Enter}",
      );

      expect(onSubmit).not.toHaveBeenCalled();
    });
  });
});
