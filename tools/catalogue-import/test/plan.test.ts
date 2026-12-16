import assert from "node:assert/strict";
import { describe, it } from "node:test";
import {
  MAX_IMAGE_BYTES,
  planImport,
  planTotals,
  toLocalCatalogue,
  type FoundFolder,
  type RemoteProduct,
} from "../src/plan.ts";

const file = (folder: string, fileName: string, sizeBytes = 1000) => ({
  fileName,
  path: `/in/${folder}/${fileName}`,
  sizeBytes,
});

const found: FoundFolder = {
  categories: [
    {
      folderName: "Jams & Syrups",
      files: [
        file("Jams & Syrups", "Herbapol Peach Jam 280g.jpg"),
        file("Jams & Syrups", "Lowicz Cherry Jam 450g.webp"),
        file("Jams & Syrups", "Lowicz Cherry Jam 280g.webp"),
      ],
    },
    {
      folderName: "Drinks",
      files: [
        file("Drinks", "Tymbark Apple & Mint 1L.webp"),
        file("Drinks", "Tymbark Apple & Mint 2L.webp"),
        file("Drinks", "Tymbark Apple & Mint 500ml.webp"),
        file("Drinks", "Tymbark Apple Mint 250ml.webp"),
        file("Drinks", "Tymbark Cherry&Apple 1L.webp"),
        file("Drinks", "Tymbark Cherry & Apple 2L.webp"),
      ],
    },
    {
      folderName: "Baked  Goods",
      files: [file("Baked  Goods", "Walnut Roll.png")],
    },
  ],
  stray: [],
};

const local = toLocalCatalogue(found);
const products = (category: number) =>
  local.categories[category].products.map((product) => [
    product.name,
    product.variants.map((variant) => variant.label),
  ]);

describe("toLocalCatalogue", () => {
  it("makes one product per name, with a variant per size, smallest first", () => {
    assert.deepEqual(
      local.categories.map((category) => category.name),
      ["Jams & Syrups", "Drinks", "Baked Goods"],
    );
    assert.deepEqual(products(0), [
      ["Herbapol Peach Jam", ["280g"]],
      ["Lowicz Cherry Jam", ["280g", "450g"]],
    ]);
    assert.deepEqual(products(2), [["Walnut Roll", ["Standard"]]]);
  });

  it("groups names that differ only in case or punctuation, using the most common spelling", () => {
    assert.deepEqual(products(1), [
      ["Tymbark Apple & Mint", ["250ml", "500ml", "1L", "2L"]],
      // "cherryapple" and "cherry-apple" are different slugs: left for staff to merge
      ["Tymbark Cherry&Apple", ["1L"]],
      ["Tymbark Cherry & Apple", ["2L"]],
    ]);
  });

  it("uses the smallest size's photo and lists the rest as unused", () => {
    const cherry = local.categories[0].products[1];
    assert.deepEqual(cherry.image, {
      path: "/in/Jams & Syrups/Lowicz Cherry Jam 280g.webp",
      contentType: "image/webp",
      sizeBytes: 1000,
    });
    assert.deepEqual(cherry.unusedImages, [
      "/in/Jams & Syrups/Lowicz Cherry Jam 450g.webp",
    ]);
    assert.deepEqual(cherry.variants[1], {
      label: "450g",
      unitSize: "450",
      unitSizeUom: "G",
      path: "/in/Jams & Syrups/Lowicz Cherry Jam 450g.webp",
    });
    assert.equal(
      local.categories[2].products[0].image.contentType,
      "image/png",
    );
  });

  it("reports what it can't import", () => {
    const result = toLocalCatalogue({
      categories: [
        {
          folderName: "Drinks",
          files: [
            file("Drinks", "Photo.HEIC"),
            file("Drinks", "Huge 1L.jpg", MAX_IMAGE_BYTES + 1),
            file("Drinks", "Orangeade 1.25L.webp"),
            file("Drinks", "orangeade 1.25l.png"),
          ],
        },
      ],
      stray: ["/in/notes.txt"],
    });
    assert.deepEqual(
      result.problems.map((problem) => [problem.path, problem.reason]),
      [
        ["/in/notes.txt", "not an image inside a category folder"],
        ["/in/Drinks/Photo.HEIC", "not a JPEG, PNG or WebP image"],
        ["/in/Drinks/Huge 1L.jpg", "larger than 20 MB"],
        [
          "/in/Drinks/orangeade 1.25l.png",
          "same product and size as Orangeade 1.25L.webp",
        ],
      ],
    );
    assert.equal(result.categories[0].products.length, 1);
  });
});

const remote = (
  id: string,
  name: string,
  categoryId: string,
  variantLabels: string[],
  hasImage = true,
): RemoteProduct => ({
  id,
  name,
  slug: name.toLowerCase().replace(/\W+/g, "-"),
  categoryId,
  hasImage,
  variantLabels,
});

describe("planImport", () => {
  it("creates everything into an empty catalogue", () => {
    assert.deepEqual(planTotals(planImport(local, [], [])), {
      newCategories: 3,
      existingCategories: 0,
      newProducts: 6,
      newVariants: 10,
      variantsForExisting: 0,
      imagesForExisting: 0,
      unchanged: 0,
      unusedImages: 4,
    });
  });

  it("reuses categories by name or slug, and adds missing sizes and images to existing products", () => {
    const plan = planImport(
      local,
      [
        { id: "jams", name: "jams & syrups", slug: "jams-syrups" },
        { id: "baked", name: "Baked goods!", slug: "baked-goods" },
      ],
      [
        // every size and an image: unchanged
        remote("p1", "HERBAPOL PEACH JAM", "jams", ["280 G"]),
        // missing 450g, and no image
        remote("p2", "Lowicz Cherry Jam", "jams", ["280g"], false),
        // same name, other category: not a match
        remote("p3", "Walnut Roll", "elsewhere", ["Standard"]),
      ],
    );
    assert.equal(plan.categories[0].existingId, "jams");
    assert.equal(plan.categories[1].existingId, null);
    assert.equal(plan.categories[2].existingId, "baked");
    assert.equal(plan.categories[0].unchanged, 1);
    assert.deepEqual(
      plan.categories[0].update.map((update) => [
        update.productId,
        update.addVariants.map((variant) => variant.label),
        update.addImage,
      ]),
      [["p2", ["450g"], true]],
    );
    assert.equal(plan.categories[0].create.length, 0);
    assert.deepEqual(
      plan.categories[2].create.map((product) => product.name),
      ["Walnut Roll"],
    );
  });

  it("adds only the image when every size is there", () => {
    const plan = planImport(
      local,
      [{ id: "jams", name: "Jams & Syrups", slug: "jams-syrups" }],
      [remote("p2", "Lowicz Cherry Jam", "jams", ["280g", "450g"], false)],
    );
    assert.deepEqual(
      plan.categories[0].update.map((update) => [
        update.addVariants.length,
        update.addImage,
      ]),
      [[0, true]],
    );
  });

  it("doesn't treat a suffixed slug as the same product", () => {
    const plan = planImport(
      local,
      [{ id: "baked", name: "Baked Goods", slug: "baked-goods" }],
      [
        {
          ...remote("p4", "Walnut Roll (old)", "baked", ["Standard"]),
          slug: "walnut-roll-2",
        },
      ],
    );
    assert.equal(plan.categories[2].create.length, 1);
  });
});
