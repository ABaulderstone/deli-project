/**
 * Reading the client's folder, and working out what an import would change compared with what the
 * API already has. Everything except `scanFolder` is pure and unit tested.
 */
import { readdirSync, statSync } from "node:fs";
import { extname, join } from "node:path";
import {
  cleanText,
  parseProductName,
  slugify,
  type ParsedProduct,
  type Variant,
} from "./names.ts";

/** The API's limits (`POST /products/{id}/image/uploads`, `CreateProductRequest`, variants). */
export const MAX_IMAGE_BYTES = 20 * 1024 * 1024;
const MAX_NAME_LENGTH = 255;
const MAX_LABEL_LENGTH = 50;
const MAX_VARIANTS = 50;

const CONTENT_TYPES: Record<string, string> = {
  ".jpg": "image/jpeg",
  ".jpeg": "image/jpeg",
  ".png": "image/png",
  ".webp": "image/webp",
};

/** A file as found on disk. */
export type FoundFile = { fileName: string; path: string; sizeBytes: number };
export type FoundCategory = { folderName: string; files: FoundFile[] };
export type FoundFolder = {
  categories: FoundCategory[];
  /** Files directly in the root folder, and folders nested inside a category: both ignored. */
  stray: string[];
};

export type ImageFile = {
  path: string;
  contentType: string;
  sizeBytes: number;
};
/** One size of a product, and the file it came from. */
export type LocalVariant = Variant & { path: string };
/**
 * A product the folder describes: every file whose name is the same apart from its size (and
 * case or punctuation) becomes one product, with one variant per file, smallest first.
 */
export type LocalProduct = {
  name: string;
  variants: LocalVariant[];
  /** The photo used: the smallest size's (a product has one image). */
  image: ImageFile;
  /** The other sizes' photos, unused until variants can have their own. */
  unusedImages: string[];
};
export type LocalCategory = { name: string; products: LocalProduct[] };
/** A file that won't be imported, and why. */
export type Problem = { path: string; reason: string };
export type LocalCatalogue = {
  categories: LocalCategory[];
  problems: Problem[];
};

/** What the API already has (from `GET /categories` and `GET /products`). */
export type RemoteCategory = { id: string; name: string; slug: string };
export type RemoteProduct = {
  id: string;
  name: string;
  slug: string;
  categoryId: string;
  hasImage: boolean;
  variantLabels: string[];
};

/** An existing product the import adds to: missing sizes, and the image if it has none. */
export type ProductUpdate = {
  productId: string;
  product: LocalProduct;
  addVariants: LocalVariant[];
  addImage: boolean;
};
export type CategoryPlan = {
  name: string;
  /** The existing category's id, or null when it will be created. */
  existingId: string | null;
  create: LocalProduct[];
  update: ProductUpdate[];
  /** Products that exist with every size and an image: left alone. */
  unchanged: number;
};
export type ImportPlan = { categories: CategoryPlan[] };

const isHidden = (name: string) => name.startsWith(".");

/** Reads the folder: one level of category folders, each holding image files. */
export const scanFolder = (root: string): FoundFolder => {
  const categories: FoundCategory[] = [];
  const stray: string[] = [];
  const entries = readdirSync(root, { withFileTypes: true })
    .filter((entry) => !isHidden(entry.name))
    .sort((a, b) => a.name.localeCompare(b.name));
  for (const entry of entries) {
    const path = join(root, entry.name);
    if (!entry.isDirectory()) {
      stray.push(path);
      continue;
    }
    const files: FoundFile[] = [];
    const inner = readdirSync(path, { withFileTypes: true })
      .filter((child) => !isHidden(child.name))
      .sort((a, b) => a.name.localeCompare(b.name));
    for (const child of inner) {
      const childPath = join(path, child.name);
      if (child.isFile()) {
        files.push({
          fileName: child.name,
          path: childPath,
          sizeBytes: statSync(childPath).size,
        });
      } else {
        stray.push(childPath);
      }
    }
    categories.push({ folderName: entry.name, files });
  }
  return { categories, stray };
};

/** Two names are the same product if they match ignoring case, or have the same slug. */
const nameKey = (name: string) => slugify(name) || name.toLowerCase();
/** Variant labels compare ignoring case and spaces, so "280 g" typed in the CRM matches "280g". */
const labelKey = (label: string) => label.toLowerCase().replace(/\s+/g, "");

type ParsedFile = ParsedProduct & { file: FoundFile; contentType: string };

/** The name most of a product's files use; on a tie, the smallest size's. */
const commonName = (files: ParsedFile[]): string => {
  const counts = new Map<string, number>();
  for (const file of files)
    counts.set(file.baseName, (counts.get(file.baseName) ?? 0) + 1);
  let best = files[0].baseName;
  for (const file of files)
    if (counts.get(file.baseName)! > counts.get(best)!) best = file.baseName;
  return best;
};

/** Turns the files into products, and lists the files that can't be imported. */
export const toLocalCatalogue = (found: FoundFolder): LocalCatalogue => {
  const problems: Problem[] = found.stray.map((path) => ({
    path,
    reason: "not an image inside a category folder",
  }));
  const categories: LocalCategory[] = [];
  for (const folder of found.categories) {
    const name = cleanText(folder.folderName);
    if (!name) {
      problems.push({
        path: folder.folderName,
        reason: "category folder has no usable name",
      });
      continue;
    }
    // group the usable files by product, keeping the folder's order of first appearance
    const groups = new Map<string, ParsedFile[]>();
    for (const file of folder.files) {
      const contentType = CONTENT_TYPES[extname(file.fileName).toLowerCase()];
      if (!contentType) {
        problems.push({
          path: file.path,
          reason: "not a JPEG, PNG or WebP image",
        });
        continue;
      }
      if (file.sizeBytes > MAX_IMAGE_BYTES) {
        problems.push({ path: file.path, reason: "larger than 20 MB" });
        continue;
      }
      const parsed = parseProductName(file.fileName);
      if (!parsed.baseName || parsed.baseName.length > MAX_NAME_LENGTH) {
        problems.push({
          path: file.path,
          reason: "name is empty or over 255 characters",
        });
        continue;
      }
      if (parsed.variant.label.length > MAX_LABEL_LENGTH) {
        problems.push({
          path: file.path,
          reason: "size label is over 50 characters",
        });
        continue;
      }
      const key = nameKey(parsed.baseName);
      const group = groups.get(key) ?? groups.set(key, []).get(key)!;
      const twin = group.find(
        (other) =>
          labelKey(other.variant.label) === labelKey(parsed.variant.label),
      );
      if (twin) {
        problems.push({
          path: file.path,
          reason: `same product and size as ${twin.file.fileName}`,
        });
        continue;
      }
      if (group.length === MAX_VARIANTS) {
        problems.push({
          path: file.path,
          reason: `more than ${MAX_VARIANTS} sizes of one product`,
        });
        continue;
      }
      group.push({ ...parsed, file, contentType });
    }
    const products = [...groups.values()].map((group): LocalProduct => {
      const files = [...group].sort((a, b) => a.sizeOrder - b.sizeOrder);
      const [first, ...rest] = files;
      return {
        name: commonName(files),
        variants: files.map(({ variant, file }) => ({
          ...variant,
          path: file.path,
        })),
        image: {
          path: first.file.path,
          contentType: first.contentType,
          sizeBytes: first.file.sizeBytes,
        },
        unusedImages: rest.map(({ file }) => file.path),
      };
    });
    categories.push({ name, products });
  }
  return { categories, problems };
};

/** Whether an existing name (and its slug) is the same as a local name, ignoring case and punctuation. */
const sameName = (local: string, remoteName: string, remoteSlug: string) =>
  local.toLowerCase() === remoteName.toLowerCase() ||
  (slugify(local) !== "" && slugify(local) === remoteSlug);

/**
 * Compares the folder with the API's catalogue. Categories match by name or slug; products match
 * by name or slug within their category (so a product that's been moved to another category in
 * the CRM would be created again), and their variants by label.
 */
export const planImport = (
  local: LocalCatalogue,
  remoteCategories: RemoteCategory[],
  remoteProducts: RemoteProduct[],
): ImportPlan => ({
  categories: local.categories.map((category) => {
    const existing = remoteCategories.find((remote) =>
      sameName(category.name, remote.name, remote.slug),
    );
    const plan: CategoryPlan = {
      name: category.name,
      existingId: existing?.id ?? null,
      create: [],
      update: [],
      unchanged: 0,
    };
    const inCategory = existing
      ? remoteProducts.filter((product) => product.categoryId === existing.id)
      : [];
    for (const product of category.products) {
      const match = inCategory.find((remote) =>
        // a suffixed slug ("-2") is another product, so compare names, then the exact slug
        sameName(product.name, remote.name, remote.slug),
      );
      if (!match) {
        plan.create.push(product);
        continue;
      }
      const labels = new Set(match.variantLabels.map(labelKey));
      const addVariants = product.variants.filter(
        (variant) => !labels.has(labelKey(variant.label)),
      );
      const addImage = !match.hasImage;
      if (addVariants.length || addImage)
        plan.update.push({
          productId: match.id,
          product,
          addVariants,
          addImage,
        });
      else plan.unchanged++;
    }
    return plan;
  }),
});

const sum = <T>(items: T[], count: (item: T) => number) =>
  items.reduce((total, item) => total + count(item), 0);

export const planTotals = (plan: ImportPlan) => {
  const updates = plan.categories.flatMap((category) => category.update);
  return {
    newCategories: plan.categories.filter((category) => !category.existingId)
      .length,
    existingCategories: plan.categories.filter(
      (category) => category.existingId,
    ).length,
    newProducts: sum(plan.categories, (category) => category.create.length),
    newVariants: sum(plan.categories, (category) =>
      sum(category.create, (product) => product.variants.length),
    ),
    variantsForExisting: sum(updates, (update) => update.addVariants.length),
    imagesForExisting: updates.filter((update) => update.addImage).length,
    unchanged: sum(plan.categories, (category) => category.unchanged),
    unusedImages: sum(plan.categories, (category) =>
      sum(category.create, (product) => product.unusedImages.length),
    ),
  };
};
