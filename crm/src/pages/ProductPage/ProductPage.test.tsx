import { screen, waitFor, within } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { describe, expect, it } from "vitest";
import { mockFetch, respond, signedIn } from "../../test/mock-fetch";
import {
  categoryResponse,
  productResponse,
  variantResponse,
  productPage,
} from "../../test/product-fixtures";
import { renderRoute } from "../../test/test-utils";
import type { ProductResponse } from "../../features/products/types";

const cheese = categoryResponse();
const deli = categoryResponse({ id: "c-deli", name: "Deli", active: false });

const small = variantResponse({
  id: "v-small",
  label: "200 g",
  unitSize: "200.00",
  unitSizeUom: "G",
  price: "10.00",
  wholesalePrice: "6.00",
});
const large = variantResponse({
  id: "v-large",
  label: "Whole wheel",
  sortOrder: 1,
});
const brie = productResponse({
  description: "Soft cow's milk cheese.",
  variants: [small, large],
});

const heading = (name: string) =>
  screen.findByRole("heading", { level: 1, name });
const dialog = (name: string) => screen.getByRole("dialog", { name });
const variantRows = () =>
  within(screen.getByRole("table")).getAllByRole("row").slice(1);

async function openPage(
  routes: Parameters<typeof mockFetch>[0] = {},
  product: ProductResponse = brie,
) {
  const api = mockFetch({
    ...signedIn(),
    "GET /categories": respond.json(200, [cheese, deli]),
    "GET /products/p-brie": respond.json(200, product),
    ...routes,
  });
  const rendered = renderRoute("/products/p-brie");
  await screen.findByLabelText("Name");
  return { api, ...rendered };
}

describe("ProductPage", () => {
  describe("details", () => {
    it("starts from the product, with the variants listed below", async () => {
      await openPage();

      expect(await heading("Brie")).toBeInTheDocument();
      expect(screen.getByLabelText("Name")).toHaveValue("Brie");
      expect(screen.getByLabelText("Slug")).toHaveValue("brie");
      expect(screen.getByLabelText("Category")).toHaveValue("c-cheese");
      expect(screen.getByLabelText("Description")).toHaveValue(
        "Soft cow's milk cheese.",
      );
      expect(screen.getByRole("switch", { name: "Active" })).toBeChecked();
      // nothing to save yet
      expect(
        screen.getByRole("button", { name: "Save changes" }),
      ).toBeDisabled();
      // inactive categories can still be chosen, and are labelled
      expect(
        screen.getByRole("option", { name: "Deli (inactive)" }),
      ).toBeInTheDocument();

      const [first, second] = variantRows();
      expect(first).toHaveTextContent("200 g200 g10.006.0040%");
      // missing values show as a dash
      expect(second).toHaveTextContent("Whole wheel————");
      expect(screen.queryByText("Product created")).not.toBeInTheDocument();
    });

    it("saves only the changed fields and shows the result", async () => {
      const saved = productResponse({
        ...brie,
        name: "Brie de Meaux",
        description: null,
        category: { id: "c-deli", name: "Deli", active: false },
      });
      const { api, user } = await openPage({
        "PATCH /products/p-brie": respond.json(200, saved),
        "GET /products": respond.json(200, productPage([saved])),
      });

      const name = screen.getByLabelText("Name");
      await user.clear(name);
      await user.type(name, "Brie de Meaux");
      await user.clear(screen.getByLabelText("Description"));
      await user.selectOptions(screen.getByLabelText("Category"), "c-deli");
      await user.click(screen.getByRole("button", { name: "Save changes" }));

      expect(await heading("Brie de Meaux")).toBeInTheDocument();
      expect(screen.getByText("Changes saved.")).toBeInTheDocument();
      expect(
        screen.getByRole("button", { name: "Save changes" }),
      ).toBeDisabled();

      const [patch] = api.to("PATCH /products/p-brie");
      expect(patch.headers["X-XSRF-TOKEN"]).toBeTruthy();
      // renaming leaves the slug alone; a cleared description is "" (null means unchanged)
      expect(patch.body).toEqual({
        name: "Brie de Meaux",
        categoryId: "c-deli",
        description: "",
      });
    });

    it("undoes unsaved edits", async () => {
      const { user } = await openPage();

      await user.type(screen.getByLabelText("Name"), " AOP");
      await user.click(screen.getByRole("button", { name: "Undo changes" }));

      expect(screen.getByLabelText("Name")).toHaveValue("Brie");
      expect(
        screen.getByRole("button", { name: "Save changes" }),
      ).toBeDisabled();
    });

    it("puts a taken slug on the slug field", async () => {
      const { user } = await openPage({
        "PATCH /products/p-brie": respond.problem(409, "conflict", {
          detail: "Slug 'camembert' already exists",
        }),
      });

      const slug = screen.getByLabelText("Slug");
      await user.clear(slug);
      await user.type(slug, "camembert");
      await user.click(screen.getByRole("button", { name: "Save changes" }));

      expect(
        await screen.findByText("Slug 'camembert' already exists"),
      ).toBeInTheDocument();
      expect(slug).toHaveAttribute("aria-invalid", "true");
    });

    it("asks before leaving with unsaved edits", async () => {
      const { user, router } = await openPage({
        "GET /products": respond.json(200, productPage([brie])),
      });

      await user.type(screen.getByLabelText("Name"), " AOP");
      await user.click(screen.getByRole("link", { name: "Back to products" }));

      const prompt = dialog("Discard changes?");
      await user.click(
        within(prompt).getByRole("button", { name: "Keep editing" }),
      );
      expect(router.state.location.pathname).toBe("/products/p-brie");
      expect(screen.getByLabelText("Name")).toHaveValue("Brie AOP");
    });

    it("says it was just created when coming from the new-product form", async () => {
      mockFetch({
        ...signedIn(),
        "GET /categories": respond.json(200, [cheese]),
        "GET /products/p-brie": respond.json(200, brie),
      });
      renderRoute({
        pathname: "/products/p-brie",
        state: { created: true },
      });

      expect(await screen.findByText("Product created")).toBeInTheDocument();
    });
  });

  describe("variants", () => {
    it("adds a variant at the end", async () => {
      const added = variantResponse({
        id: "v-half",
        label: "Half wheel",
        price: "45.00",
        sortOrder: 2,
      });
      const { api, user } = await openPage({
        "GET /products/p-brie": [
          respond.json(200, brie),
          respond.json(200, { ...brie, variants: [small, large, added] }),
        ],
        "POST /products/p-brie/variants": respond.json(201, added),
        "GET /products": respond.json(200, productPage([brie])),
      });

      await user.click(screen.getByRole("button", { name: "Add variant" }));
      const add = dialog("Add variant");
      await user.type(within(add).getByLabelText("Label"), "Half wheel");
      await user.type(within(add).getByLabelText("Price"), "45");
      await user.click(
        within(add).getByRole("button", { name: "Add variant" }),
      );

      expect(await screen.findByText("Half wheel")).toBeInTheDocument();
      expect(variantRows()).toHaveLength(3);
      const [post] = api.to("POST /products/p-brie/variants");
      expect(post.body).toEqual({ label: "Half wheel", price: "45.00" });
    });

    it("catches a label another variant already has, ignoring case, before saving", async () => {
      const { api, user } = await openPage();

      await user.click(screen.getByRole("button", { name: "Add variant" }));
      const add = dialog("Add variant");
      await user.type(within(add).getByLabelText("Label"), "WHOLE WHEEL");
      await user.click(
        within(add).getByRole("button", { name: "Add variant" }),
      );

      expect(
        await within(add).findByText("Another variant already has this label"),
      ).toBeInTheDocument();
      expect(api.to("POST /products/p-brie/variants")).toHaveLength(0);
    });

    it("replaces a variant, sending cleared values as null", async () => {
      const edited = {
        ...small,
        label: "250 g",
        price: null,
        unitSize: "250.00",
      };
      const { api, user } = await openPage({
        "GET /products/p-brie": [
          respond.json(200, brie),
          respond.json(200, { ...brie, variants: [edited, large] }),
        ],
        "PUT /products/p-brie/variants/v-small": respond.json(200, edited),
        "GET /products": respond.json(200, productPage([brie])),
      });

      await user.click(screen.getByRole("button", { name: "Edit 200 g" }));
      const edit = dialog("Edit 200 g");
      const label = within(edit).getByLabelText("Label");
      await user.clear(label);
      await user.type(label, "250 g");
      const size = within(edit).getByLabelText("Size");
      await user.clear(size);
      await user.type(size, "250");
      await user.clear(within(edit).getByLabelText("Price"));
      await user.click(within(edit).getByRole("button", { name: "Save" }));

      expect(
        await screen.findByRole("button", { name: "Edit 250 g" }),
      ).toBeInTheDocument();
      const [put] = api.to("PUT /products/p-brie/variants/v-small");
      expect(put.body).toEqual({
        label: "250 g",
        unitSize: "250",
        unitSizeUom: "G",
        price: null,
        wholesalePrice: "6.00",
        active: true,
      });
    });

    it("won't switch off the only active variant", async () => {
      const { user } = await openPage(
        {},
        { ...brie, variants: [small, { ...large, active: false }] },
      );

      expect(
        within(variantRows()[1]).getByText("Inactive"),
      ).toBeInTheDocument();
      await user.click(screen.getByRole("button", { name: "Edit 200 g" }));

      const edit = dialog("Edit 200 g");
      expect(
        within(edit).getByRole("switch", { name: "Active" }),
      ).toBeDisabled();
      expect(
        within(edit).getByText(/This is the only active variant/),
      ).toBeInTheDocument();
    });

    it("shows a conflict from the server in the dialog", async () => {
      const { user } = await openPage({
        "PUT /products/p-brie/variants/v-small": respond.problem(
          409,
          "conflict",
          {
            detail:
              "'200 g' is the only active variant of 'Brie'. Activate another variant first",
          },
        ),
      });

      await user.click(screen.getByRole("button", { name: "Edit 200 g" }));
      const edit = dialog("Edit 200 g");
      await user.click(within(edit).getByRole("switch", { name: "Active" }));
      await user.click(within(edit).getByRole("button", { name: "Save" }));

      expect(
        await within(edit).findByText(/is the only active variant of 'Brie'/),
      ).toBeInTheDocument();
    });

    it("deletes a variant after confirming, with Cancel as the default", async () => {
      const { api, user } = await openPage({
        "GET /products/p-brie": [
          respond.json(200, brie),
          respond.json(200, { ...brie, variants: [large] }),
        ],
        "DELETE /products/p-brie/variants/v-small": respond.empty(204),
        "GET /products": respond.json(200, productPage([brie])),
      });

      await user.click(screen.getByRole("button", { name: "Delete 200 g" }));
      const confirm = dialog("Delete 200 g?");
      expect(
        within(confirm).getByRole("button", { name: "Cancel" }),
      ).toHaveAttribute("data-autofocus");
      await user.click(
        within(confirm).getByRole("button", { name: "Delete variant" }),
      );

      await screen.findByRole("button", { name: "Delete Whole wheel" });
      expect(variantRows()).toHaveLength(1);
      expect(api.to("DELETE /products/p-brie/variants/v-small")).toHaveLength(
        1,
      );
    });

    it("explains instead of deleting the only variant", async () => {
      const { api, user } = await openPage({}, { ...brie, variants: [small] });

      await user.click(screen.getByRole("button", { name: "Delete 200 g" }));

      const blocked = dialog("Delete 200 g?");
      expect(
        within(blocked).getByText(/every product needs at least one/),
      ).toBeInTheDocument();
      expect(
        within(blocked).queryByRole("button", { name: "Delete variant" }),
      ).not.toBeInTheDocument();
      await user.click(within(blocked).getByRole("button", { name: "OK" }));
      expect(api.to("DELETE /products/p-brie/variants/v-small")).toHaveLength(
        0,
      );
    });

    it("moves a variant, sending the full new order", async () => {
      const reordered = { ...brie, variants: [large, small] };
      const { api, user } = await openPage({
        "PUT /products/p-brie/variants/order": respond.json(200, reordered),
      });

      await user.click(screen.getByRole("button", { name: "Move 200 g down" }));

      expect(variantRows()[0]).toHaveTextContent("Whole wheel");
      const [put] = api.to("PUT /products/p-brie/variants/order");
      expect(put.body).toEqual({ variantIds: ["v-large", "v-small"] });
      // the moved row is now last, so focus goes to its other move button
      expect(
        screen.getByRole("button", { name: "Move 200 g up" }),
      ).toHaveFocus();
    });

    it("puts the order back when a move fails", async () => {
      const { user } = await openPage({
        "PUT /products/p-brie/variants/order": respond.problem(
          400,
          "validation-error",
          {
            detail: "Validation failed",
            errors: {
              variantIds: [
                "must list each of the product's variants exactly once",
              ],
            },
          },
        ),
      });

      await user.click(screen.getByRole("button", { name: "Move 200 g down" }));

      expect(
        await screen.findByText("Couldn't save the new order"),
      ).toBeInTheDocument();
      expect(variantRows()[0]).toHaveTextContent("200 g");
    });
  });

  describe("image", () => {
    const IMAGE_URL =
      "http://127.0.0.1:10000/devstoreaccount1/product-images/abc.jpg";
    const BLOB_PATH = "/devstoreaccount1/uploads/p-brie/u-1";
    const upload = {
      uploadId: "u-1",
      uploadUrl: `http://127.0.0.1:10000${BLOB_PATH}?sig=signed`,
      expiresAt: "2026-12-06T10:10:00Z",
      headers: { "x-ms-blob-type": "BlockBlob", "Content-Type": "image/jpeg" },
      maxBytes: 20971520,
    };
    const photo = () =>
      new File([new Uint8Array(2048)], "brie.jpg", { type: "image/jpeg" });
    const withImage = (altText: string | null) => ({
      ...brie,
      image: { url: IMAGE_URL, altText },
    });

    it("shows a placeholder and offers an upload when there's no image", async () => {
      await openPage();

      const section = screen.getByRole("region", { name: "Image" });
      expect(
        within(section).getByRole("img", { name: "No image" }),
      ).toBeInTheDocument();
      expect(
        within(section).getByRole("button", { name: "Upload image" }),
      ).toBeInTheDocument();
      expect(
        within(section).queryByRole("button", { name: "Remove image" }),
      ).not.toBeInTheDocument();
    });

    it("shows the image, and says the product name stands in for missing alt text", async () => {
      await openPage({}, withImage(null));

      const section = screen.getByRole("region", { name: "Image" });
      expect(
        within(section).getByRole("img", { name: "Brie" }),
      ).toHaveAttribute("src", IMAGE_URL);
      expect(section).toHaveTextContent(
        "None: the storefront uses the product name, “Brie”.",
      );
      expect(
        within(section).getByRole("link", { name: "Open full size" }),
      ).toHaveAttribute("href", IMAGE_URL);
    });

    it("previews the chosen file, uploads it straight to storage, then shows the processed image", async () => {
      let finishProcessing!: () => void;
      const processing = new Promise<void>((resolve) => {
        finishProcessing = resolve;
      });
      const { api, user } = await openPage({
        "POST /products/p-brie/image/uploads": respond.json(200, upload),
        [`PUT ${BLOB_PATH}`]: respond.empty(201),
        // held open, so the "Processing…" state can be checked
        "PUT /products/p-brie/image": async (request) => {
          await processing;
          return respond.json(200, withImage("A wedge of brie"))(request);
        },
        "GET /products": respond.json(200, productPage([])),
      });

      await user.click(screen.getByRole("button", { name: "Upload image" }));
      const uploadDialog = dialog("Upload image");
      const file = photo();
      await user.upload(
        within(uploadDialog).getByLabelText("Image file"),
        file,
      );

      // the preview is local: nothing has been sent yet
      expect(
        within(uploadDialog).getByRole("img", {
          name: "Preview of the chosen image",
        }),
      ).toHaveAttribute("src", expect.stringMatching(/^blob:/));
      expect(uploadDialog).toHaveTextContent("brie.jpg · 2 KB");
      expect(api.to("POST /products/p-brie/image/uploads")).toHaveLength(0);

      await user.type(
        within(uploadDialog).getByLabelText("Alt text (optional)"),
        "A wedge of brie",
      );
      await user.click(
        within(uploadDialog).getByRole("button", { name: "Upload image" }),
      );

      expect(
        await within(uploadDialog).findByRole("button", {
          name: "Processing…",
        }),
      ).toBeDisabled();
      expect(within(uploadDialog).getByRole("status")).toHaveTextContent(
        /removing location data/,
      );
      finishProcessing();
      await waitFor(() =>
        expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
      );

      expect(api.to("POST /products/p-brie/image/uploads")[0].body).toEqual({
        contentType: "image/jpeg",
        sizeBytes: 2048,
      });
      // the file goes to storage with the listed headers, and no CSRF token
      const [blobPut] = api.to(`PUT ${BLOB_PATH}`);
      expect(blobPut.body).toBe(file);
      expect(blobPut.headers).toEqual(upload.headers);
      expect(api.to("PUT /products/p-brie/image")[0].body).toEqual({
        uploadId: "u-1",
        altText: "A wedge of brie",
      });
      const section = screen.getByRole("region", { name: "Image" });
      expect(
        within(section).getByRole("img", { name: "A wedge of brie" }),
      ).toHaveAttribute("src", IMAGE_URL);
    });

    it("refuses an unsupported file before uploading anything", async () => {
      const { api } = await openPage();
      // the file picker's accept filter can be bypassed (drag and drop, "All files")
      const user = userEvent.setup({ applyAccept: false });

      await user.click(screen.getByRole("button", { name: "Upload image" }));
      const uploadDialog = dialog("Upload image");
      const input = within(uploadDialog).getByLabelText("Image file");
      await user.upload(
        input,
        new File(["x"], "IMG_0001.HEIC", { type: "image/heic" }),
      );

      expect(input).toHaveAccessibleDescription(/HEIC photos aren't supported/);
      expect(input).toHaveAttribute("aria-invalid", "true");
      expect(
        within(uploadDialog).queryByRole("img", {
          name: "Preview of the chosen image",
        }),
      ).not.toBeInTheDocument();
      await user.click(
        within(uploadDialog).getByRole("button", { name: "Upload image" }),
      );
      expect(input).toHaveAccessibleDescription(/Choose an image to upload/);
      expect(api.to("POST /products/p-brie/image/uploads")).toHaveLength(0);
    });

    it("shows why the API refused the file, and keeps the dialog open", async () => {
      const { user } = await openPage({
        "POST /products/p-brie/image/uploads": respond.json(200, upload),
        [`PUT ${BLOB_PATH}`]: respond.empty(201),
        "PUT /products/p-brie/image": respond.problem(400, "validation-error", {
          errors: {
            uploadId: [
              "the image is 36.2 megapixels; the most allowed is 25.0",
            ],
          },
        }),
      });

      await user.click(screen.getByRole("button", { name: "Upload image" }));
      const uploadDialog = dialog("Upload image");
      await user.upload(
        within(uploadDialog).getByLabelText("Image file"),
        photo(),
      );
      await user.click(
        within(uploadDialog).getByRole("button", { name: "Upload image" }),
      );

      expect(
        await within(uploadDialog).findByText(
          "The image is 36.2 megapixels; the most allowed is 25.0.",
        ),
      ).toBeInTheDocument();
      expect(
        within(uploadDialog).getByRole("button", { name: "Upload image" }),
      ).toBeEnabled();
    });

    it("says when storage refused the upload", async () => {
      const { user, api } = await openPage({
        "POST /products/p-brie/image/uploads": respond.json(200, upload),
        [`PUT ${BLOB_PATH}`]: respond.empty(403),
      });

      await user.click(screen.getByRole("button", { name: "Upload image" }));
      const uploadDialog = dialog("Upload image");
      await user.upload(
        within(uploadDialog).getByLabelText("Image file"),
        photo(),
      );
      await user.click(
        within(uploadDialog).getByRole("button", { name: "Upload image" }),
      );

      expect(
        await within(uploadDialog).findByText(
          "The upload link expired before the file was sent. Try again.",
        ),
      ).toBeInTheDocument();
      expect(api.to("PUT /products/p-brie/image")).toHaveLength(0);
    });

    it("edits the alt text, and blank clears it", async () => {
      const { api, user } = await openPage(
        {
          "PATCH /products/p-brie/image": [respond.json(200, withImage(null))],
        },
        withImage("Old text"),
      );

      await user.click(screen.getByRole("button", { name: "Edit alt text" }));
      const edit = dialog("Edit alt text");
      const field = within(edit).getByLabelText("Alt text");
      expect(field).toHaveValue("Old text");
      await user.clear(field);
      await user.click(within(edit).getByRole("button", { name: "Save" }));

      await waitFor(() =>
        expect(screen.queryByRole("dialog")).not.toBeInTheDocument(),
      );
      expect(api.to("PATCH /products/p-brie/image")[0].body).toEqual({
        altText: "",
      });
      expect(screen.getByRole("region", { name: "Image" })).toHaveTextContent(
        /None: the storefront uses the product name/,
      );
    });

    it("removes the image after confirming, leaving the placeholder", async () => {
      const { api, user } = await openPage({
        "GET /products/p-brie": [
          respond.json(200, withImage("A wedge of brie")),
          respond.json(200, brie),
        ],
        "DELETE /products/p-brie/image": respond.empty(204),
        "GET /products": respond.json(200, productPage([])),
      });

      await user.click(screen.getByRole("button", { name: "Remove image" }));
      const confirm = dialog("Remove image?");
      expect(
        within(confirm).getByRole("button", { name: "Cancel" }),
      ).toHaveFocus();
      await user.click(
        within(confirm).getByRole("button", { name: "Remove image" }),
      );

      expect(
        await screen.findByRole("img", { name: "No image" }),
      ).toBeInTheDocument();
      expect(api.to("DELETE /products/p-brie/image")).toHaveLength(1);
    });
  });

  describe("deleting the product", () => {
    it("deletes after confirming and returns to the list, saying so", async () => {
      const { api, user, router } = await openPage({
        "DELETE /products/p-brie": respond.empty(204),
        "GET /products": respond.json(200, productPage([])),
      });
      // unsaved edits don't trigger the discard prompt once the product is gone
      await user.type(screen.getByLabelText("Name"), " AOP");

      await user.click(screen.getByRole("button", { name: "Delete product" }));
      const confirm = dialog("Delete Brie?");
      expect(within(confirm).getByText(/its 2 variants/)).toBeInTheDocument();
      await user.click(
        within(confirm).getByRole("button", { name: "Delete product" }),
      );

      expect(await heading("Products")).toBeInTheDocument();
      expect(router.state.location.pathname).toBe("/products");
      expect(screen.getByText("Brie has been deleted.")).toBeInTheDocument();
      expect(screen.queryByText("Discard changes?")).not.toBeInTheDocument();
      expect(api.to("DELETE /products/p-brie")).toHaveLength(1);
    });
  });

  it("says when the product doesn't exist", async () => {
    mockFetch({
      ...signedIn(),
      "GET /products/missing": respond.problem(404, "not-found"),
    });
    renderRoute("/products/missing");

    expect(await heading("Product not found")).toBeInTheDocument();
    expect(
      screen.getByRole("link", { name: "Back to products" }),
    ).toHaveAttribute("href", "/products");
  });
});
