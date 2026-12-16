import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { describe, it } from "node:test";
import {
  cleanText,
  parseProductName,
  slugify,
  stripExtension,
} from "../src/names.ts";

describe("parseProductName", () => {
  const cases: [string, string, string, string | null, string | null][] = [
    // file name, product name, variant label, unitSize, unitSizeUom
    [
      "Lowicz Cherry Jam 280g.webp",
      "Lowicz Cherry Jam 280g",
      "280g",
      "280",
      "G",
    ],
    [
      "Lubella Krupczatka Flour 1kg.webp",
      "Lubella Krupczatka Flour 1kg",
      "1kg",
      "1",
      "KG",
    ],
    [
      "Vitarol Dill Pickle 1.7kg.webp",
      "Vitarol Dill Pickle 1.7kg",
      "1.7kg",
      "1.7",
      "KG",
    ],
    [
      "Tymbark Apple & Mint 500ml.webp",
      "Tymbark Apple & Mint 500ml",
      "500ml",
      "500",
      "ML",
    ],
    ["Tymbark Apple & Mint 1L.webp", "Tymbark Apple & Mint 1L", "1L", "1", "L"],
    [
      "Krakus Red Borsch 1.5lt.webp",
      "Krakus Red Borsch 1.5L",
      "1.5L",
      "1.5",
      "L",
    ],
    [
      "Winiary Mayonnaise 400 ml.webp",
      "Winiary Mayonnaise 400ml",
      "400ml",
      "400",
      "ML",
    ],
    [
      "MAMBA Fruit Chews 26.5g.webp",
      "MAMBA Fruit Chews 26.5g",
      "26.5g",
      "26.5",
      "G",
    ],
    ["Malwa Cherry Tea100g.webp", "Malwa Cherry Tea 100g", "100g", "100", "G"],
    [
      "Melvit Pearl Barley 4x100g.webp",
      "Melvit Pearl Barley 4x100g",
      "4x100g",
      null,
      null,
    ],
    [
      "Knorr Porcini Soup 16x48g.webp",
      "Knorr Porcini Soup 16x48g",
      "16x48g",
      null,
      null,
    ],
    [
      "Wawel Dark Chocolate 64% 90g.webp",
      "Wawel Dark Chocolate 64% 90g",
      "90g",
      "90",
      "G",
    ],
    [
      "Apteka  Form 4. Super Slim 40g.webp",
      "Apteka Form 4. Super Slim 40g",
      "40g",
      "40",
      "G",
    ],
    [
      "Malwa St. John`s Tea 30g.webp",
      "Malwa St. John's Tea 30g",
      "30g",
      "30",
      "G",
    ],
    [
      "Wedel Mix Chocolate 3kg.webp",
      "Wedel Mix Chocolate 3kg",
      "3kg",
      "3",
      "KG",
    ],
    [
      "Polish Vinegar 10% 500ml.webp",
      "Polish Vinegar 10% 500ml",
      "500ml",
      "500",
      "ML",
    ],
    [
      "Solidarnosc Delfina Choc. 20g.webp",
      "Solidarnosc Delfina Choc. 20g",
      "20g",
      "20",
      "G",
    ],
    [
      "Golden Praline Choc. 2.5kg.webp",
      "Golden Praline Choc. 2.5kg",
      "2.5kg",
      "2.5",
      "KG",
    ],
    ["Salt 1.1kg.webp", "Salt 1.1kg", "1.1kg", "1.1", "KG"],
    // no size: the CRM's single-size default
    ["Walnut Roll.webp", "Walnut Roll", "Standard", null, null],
    [
      "Apteka Form 11. Healthy Liver.webp",
      "Apteka Form 11. Healthy Liver",
      "Standard",
      null,
      null,
    ],
    // more than two decimals: the label keeps it, but the API couldn't store the size
    ["Odd Size 1.255kg.webp", "Odd Size 1.255kg", "1.255kg", null, null],
    // a name that is only a size isn't a size
    ["500g.webp", "500g", "Standard", null, null],
  ];
  for (const [file, name, label, unitSize, unitSizeUom] of cases) {
    it(file, () => {
      const parsed = parseProductName(file);
      assert.deepEqual(
        { name: parsed.name, variant: parsed.variant },
        { name, variant: { label, unitSize, unitSizeUom } },
      );
    });
  }

  it("gives the name without its size, and a size to order by", () => {
    const pick = (file: string) => {
      const { baseName, sizeOrder } = parseProductName(file);
      return [baseName, sizeOrder];
    };
    assert.deepEqual(pick("Tymbark Apple & Mint 500ml.webp"), [
      "Tymbark Apple & Mint",
      500,
    ]);
    assert.deepEqual(pick("Tymbark Apple & Mint 1.5lt.webp"), [
      "Tymbark Apple & Mint",
      1500,
    ]);
    assert.deepEqual(pick("Lubella Flour 1kg.webp"), ["Lubella Flour", 1000]);
    assert.deepEqual(pick("Melvit Pearl Barley 4x100g.webp"), [
      "Melvit Pearl Barley",
      400,
    ]);
    assert.deepEqual(pick("Walnut Roll.webp"), ["Walnut Roll", 0]);
  });

  it("composes decomposed (macOS) accents", () => {
    assert.equal(parseProductName("Comté 200g.jpg").name, "Comté 200g");
  });
});

describe("cleanText and stripExtension", () => {
  it("collapses whitespace and trims", () =>
    assert.equal(cleanText("  Spices   Sauces "), "Spices Sauces"));
  it("keeps dots inside the name", () =>
    assert.equal(
      stripExtension("Form. 12 Digest 40g.webp"),
      "Form. 12 Digest 40g",
    ));
  it("leaves a dotfile alone", () =>
    assert.equal(stripExtension(".hidden"), ".hidden"));
});

describe("slugify", () => {
  const { cases } = JSON.parse(
    readFileSync(
      new URL("../../../shared/slug-cases.json", import.meta.url),
      "utf8",
    ),
  ) as { cases: [string, string][] };
  for (const [input, expected] of cases) {
    it(`${JSON.stringify(input)} → ${JSON.stringify(expected)}`, () =>
      assert.equal(slugify(input), expected));
  }
});
