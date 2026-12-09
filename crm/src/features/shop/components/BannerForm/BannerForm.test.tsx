import { zodResolver } from "@hookform/resolvers/zod";
import { render, screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { useForm } from "react-hook-form";
import { describe, expect, it, vi } from "vitest";
import BannerForm from "./BannerForm";
import { bannerSchema, type BannerValues } from "./schema";

const defaults: BannerValues = {
  enabled: false,
  text: "",
  linkType: "",
  categoryId: "",
  productId: "",
  startsAt: "",
  endsAt: "",
};

function FormWrapper({
  onSubmit,
  loadingProducts = false,
}: {
  onSubmit: (values: BannerValues) => unknown;
  loadingProducts?: boolean;
}) {
  const methods = useForm<BannerValues>({
    resolver: zodResolver(bannerSchema),
    defaultValues: defaults,
  });
  return (
    <BannerForm
      methods={methods}
      onSubmit={onSubmit}
      onReset={() => methods.reset(defaults)}
      categories={[
        { id: "c-cheese", name: "Cheese", active: true },
        { id: "c-seasonal", name: "Seasonal", active: false },
      ]}
      products={loadingProducts ? undefined : [{ id: "p-brie", name: "Brie" }]}
    />
  );
}

describe("BannerForm", () => {
  it("previews the text and counts its characters", async () => {
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={vi.fn()} />);

    await user.type(screen.getByLabelText("Text"), "Open late Thursdays");

    expect(screen.getByLabelText("Text")).toHaveAccessibleDescription(
      /19 of 120 characters/,
    );
    expect(screen.getByRole("figure")).toHaveTextContent("Open late Thursdays");
  });

  it("shows the picker for the chosen link type, marking inactive categories", async () => {
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={vi.fn()} />);
    const linksTo = screen.getByLabelText("Links to");

    expect(screen.queryByLabelText("Category")).toBeNull();
    await user.selectOptions(linksTo, "A category");
    expect(
      screen.getByRole("option", { name: /Seasonal \(inactive/ }),
    ).toBeInTheDocument();
    await user.selectOptions(linksTo, "A product");
    expect(screen.getByLabelText("Product")).toBeEnabled();
    expect(screen.queryByLabelText("Category")).toBeNull();
  });

  it("disables the product picker while products load", async () => {
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={vi.fn()} loadingProducts />);

    await user.selectOptions(screen.getByLabelText("Links to"), "A product");

    expect(screen.getByLabelText("Product")).toBeDisabled();
    expect(
      screen.getByRole("option", { name: "Loading products…" }),
    ).toBeInTheDocument();
  });

  it("won't switch on without text, and explains why on the field", async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={onSubmit} />);

    await user.click(screen.getByRole("switch"));
    await user.click(screen.getByRole("button", { name: "Save" }));

    expect(screen.getByLabelText("Text")).toHaveAttribute(
      "aria-invalid",
      "true",
    );
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it("submits the switch, text, link and dates", async () => {
    const onSubmit = vi.fn();
    const user = userEvent.setup();
    render(<FormWrapper onSubmit={onSubmit} />);

    await user.click(screen.getByRole("switch"));
    await user.type(screen.getByLabelText("Text"), "Brie of the week");
    await user.selectOptions(screen.getByLabelText("Links to"), "A product");
    await user.selectOptions(screen.getByLabelText("Product"), "Brie");
    await user.type(screen.getByLabelText("Ends"), "2026-12-27T17:00");
    await user.click(screen.getByRole("button", { name: "Save" }));

    expect(onSubmit.mock.calls[0][0]).toMatchObject({
      enabled: true,
      text: "Brie of the week",
      linkType: "PRODUCT",
      productId: "p-brie",
      endsAt: "2026-12-27T17:00",
    });
  });
});
