/**
 * Imports the client's catalogue folder through the API: one category per subfolder, and one
 * inactive product per product name (files differing only in their size become one product with
 * a variant per size), with the smallest size's image uploaded. --active keeps new products
 * active (published). Dry run unless --apply. Safe to
 * run again: existing categories and products are reused, and only missing sizes and images are
 * added. See this folder's README.md.
 */
import { existsSync, readFileSync, statSync } from "node:fs";
import { resolve } from "node:path";
import { parseArgs } from "node:util";
import { Api, ApiError, SessionEndedError } from "./api.ts";
import type { Variant } from "./names.ts";
import {
  planImport,
  planTotals,
  scanFolder,
  toLocalCatalogue,
  type ImageFile,
  type ImportPlan,
  type LocalCatalogue,
  type LocalProduct,
  type LocalVariant,
  type RemoteCategory,
  type RemoteProduct,
} from "./plan.ts";
import { ask, askHidden } from "./prompt.ts";

const ENVIRONMENTS = ["dev", "staging", "prod"] as const;
type Environment = (typeof ENVIRONMENTS)[number];

/** The seeded dev editor (`backend`'s dev profile), as `backend/scripts/upload-image.sh` uses. */
const DEV_API = "http://localhost:8080";
const DEV_EMAIL = "editor@deli.dev";
const DEV_PASSWORD = "Dev-password-123!";

/** The repo root, for the gitignored `<env>.env` files (`DOMAIN=…`). */
const REPO_ROOT = new URL("../../../", import.meta.url);

const USAGE = `Usage: node src/main.ts <folder> [--env dev|staging|prod] [--apply]

  <folder>          one subfolder per category, each holding product images
  --env <env>       dev (default), staging or prod
  --api-url <url>   the API's address; default: dev ${DEV_API}, staging/prod
                    DELI_API_URL, else https://api.<DOMAIN> from the repo's <env>.env
  --email <email>   who to sign in as (staging/prod; asked for if missing)
  --apply           make the changes (without it: a dry run that only reports)
  --active          leave new products active, so they're published on the next
                    storefront build (default: inactive, for staff to check first)
  --parse-only      show how the files will be named and sized; no API needed
  -h, --help        this text`;

type CategoryResponse = { id: string; name: string; slug: string };
type ProductResponse = {
  id: string;
  name: string;
  slug: string;
  category: { id: string };
  image: unknown;
  variants: { label: string }[];
};
type Page<T> = { content: T[]; nextPage: number | null };
type UploadTicket = {
  uploadId: string;
  uploadUrl: string;
  headers: Record<string, string>;
};

const log = (message = "") => console.log(message);

const describeVariant = (variant: Variant) =>
  variant.unitSize
    ? `${variant.label} (${variant.unitSize} ${variant.unitSizeUom})`
    : `${variant.label} (no size)`;

const describeProduct = (product: LocalProduct) =>
  `${product.name}  →  ${product.variants.map(describeVariant).join(", ")}` +
  (product.unusedImages.length
    ? `  [photo: ${product.variants[0].label}; ${product.unusedImages.length} not used]`
    : "");

/** The request body for a variant: the file it came from stays here. */
const variantBody = ({ path: _path, ...variant }: LocalVariant): Variant =>
  variant;

const main = async () => {
  const { values, positionals } = parseArgs({
    allowPositionals: true,
    options: {
      env: { type: "string", default: "dev" },
      "api-url": { type: "string" },
      email: { type: "string" },
      apply: { type: "boolean", default: false },
      active: { type: "boolean", default: false },
      "parse-only": { type: "boolean", default: false },
      help: { type: "boolean", short: "h", default: false },
    },
  });
  if (values.help || positionals.length !== 1) {
    log(USAGE);
    process.exit(values.help ? 0 : 2);
  }
  const env = values.env as Environment;
  if (!ENVIRONMENTS.includes(env))
    throw new Error(`--env must be one of ${ENVIRONMENTS.join(", ")}`);

  const folder = resolve(positionals[0]);
  if (!existsSync(folder) || !statSync(folder).isDirectory())
    throw new Error(`No such folder: ${folder}`);

  const local = toLocalCatalogue(scanFolder(folder));
  if (values["parse-only"]) {
    printParsed(local);
    printProblems(local);
    return;
  }

  const apiUrl = resolveApiUrl(env, values["api-url"]);
  log(
    `${env}: ${apiUrl}${values.apply ? "" : " (dry run: nothing will change)"}`,
  );
  const api = new Api(apiUrl, log);
  await signIn(api, env, values.email);

  const [categories, products] = await Promise.all([
    loadCategories(api),
    loadProducts(api),
  ]);
  const plan = planImport(local, categories, products);
  const active = values.active;
  printPlan(plan, !values.apply, active);
  printProblems(local);

  const totals = planTotals(plan);
  if (
    totals.newCategories +
      totals.newProducts +
      totals.variantsForExisting +
      totals.imagesForExisting ===
    0
  ) {
    log("\nNothing to do: everything in the folder is already there.");
    return;
  }
  if (!values.apply) {
    log("\nDry run: nothing was changed. Add --apply to import.");
    return;
  }
  if (env !== "dev") {
    if (active) {
      log(
        `\n--active: new products will be published on ${env}'s storefront with its next build (about 5 minutes after the import).`,
      );
    }
    const typed = await ask(`\nType "${env}" to import into ${env}: `);
    if (typed !== env) {
      log("Cancelled; nothing was changed.");
      return;
    }
  }
  const failed = await runImport(api, plan, active);
  process.exitCode = failed ? 1 : 0;
};

/** Staging and prod never hard-code the domain: a flag, an env var, or the gitignored env file. */
const resolveApiUrl = (env: Environment, flag: string | undefined): string => {
  if (flag) return flag;
  if (env === "dev") return process.env.DELI_API_URL ?? DEV_API;
  if (process.env.DELI_API_URL) return process.env.DELI_API_URL;
  const file = new URL(`${env}.env`, REPO_ROOT);
  if (existsSync(file)) {
    const match = /^\s*DOMAIN\s*=\s*["']?([^"'\s#]+)/m.exec(
      readFileSync(file, "utf8"),
    );
    if (match) return `https://api.${match[1]}`;
  }
  throw new Error(
    `No API address for ${env}: pass --api-url https://api.<domain>, set DELI_API_URL, or add DOMAIN=<domain> to ${env}.env at the repo root.`,
  );
};

const signIn = async (
  api: Api,
  env: Environment,
  emailFlag: string | undefined,
) => {
  const dev = env === "dev";
  const email =
    emailFlag ??
    (dev ? (process.env.DEV_EMAIL ?? DEV_EMAIL) : await ask("Email: "));
  const password =
    dev && !emailFlag
      ? (process.env.DEV_PASSWORD ?? DEV_PASSWORD)
      : await askHidden("Password: ");
  log(`Signing in as ${email}…`);
  const { status } = await api.post<{ status: string }>("/auth/login", {
    email,
    password,
  });
  if (status === "MFA_REQUIRED") {
    const code = await askHidden("Two-factor code (or a recovery code): ");
    await api.post("/auth/mfa/verify", { code });
  } else if (status === "MFA_SETUP_REQUIRED") {
    throw new Error(
      "This account hasn't set up two-factor sign-in yet. Sign in to the CRM once to set it up, then run this again.",
    );
  } else if (status !== "SIGNED_IN") {
    throw new Error(`Unexpected sign-in status: ${status}`);
  }
};

const loadCategories = async (api: Api): Promise<RemoteCategory[]> =>
  (await api.get<CategoryResponse[]>("/categories")).map(
    ({ id, name, slug }) => ({ id, name, slug }),
  );

const loadProducts = async (api: Api): Promise<RemoteProduct[]> => {
  const products: RemoteProduct[] = [];
  for (let page: number | null = 1; page !== null;) {
    const result: Page<ProductResponse> = await api.get(
      `/products?size=100&page=${page}`,
    );
    for (const product of result.content) {
      products.push({
        id: product.id,
        name: product.name,
        slug: product.slug,
        categoryId: product.category.id,
        hasImage: product.image !== null,
        variantLabels: product.variants.map((variant) => variant.label),
      });
    }
    page = result.nextPage;
  }
  return products;
};

const printParsed = (local: LocalCatalogue) => {
  for (const category of local.categories) {
    log(`\n${category.name} (${category.products.length})`);
    for (const product of category.products)
      log(`  ${describeProduct(product)}`);
  }
  const products = local.categories.flatMap((category) => category.products);
  const variants = products.reduce(
    (sum, product) => sum + product.variants.length,
    0,
  );
  const grouped = products.filter((product) => product.variants.length > 1);
  log(
    `\n${local.categories.length} categories, ${products.length} products, ${variants} variants ` +
      `(${grouped.length} products with several sizes; ${variants - products.length} photos not used).`,
  );
};

const printPlan = (plan: ImportPlan, detailed: boolean, active: boolean) => {
  for (const category of plan.categories) {
    const parts = [
      category.create.length && `${category.create.length} new products`,
      category.update.length &&
        `${category.update.length} existing products to add to`,
      category.unchanged && `${category.unchanged} already there`,
    ].filter(Boolean);
    log(
      `\n${category.name} (${category.existingId ? "existing" : "new"} category): ${parts.join(", ") || "no products"}`,
    );
    if (!detailed) continue;
    for (const product of category.create)
      log(`  + ${describeProduct(product)}`);
    for (const update of category.update) {
      const adds = [
        ...update.addVariants.map(
          (variant) => `size ${describeVariant(variant)}`,
        ),
        ...(update.addImage ? ["image"] : []),
      ];
      log(`  ~ ${update.product.name}: add ${adds.join(", ")}`);
    }
  }
  const totals = planTotals(plan);
  log(
    `\nIn total: ${totals.newCategories} new and ${totals.existingCategories} existing categories; ` +
      `${totals.newProducts} new products (${active ? "ACTIVE: published on the next build" : "inactive"}) with ${totals.newVariants} variants ` +
      `(${totals.unusedImages} photos of other sizes not used); ` +
      `${totals.variantsForExisting} variants and ${totals.imagesForExisting} images for existing products; ` +
      `${totals.unchanged} products already complete.`,
  );
};

const printProblems = (local: LocalCatalogue) => {
  if (!local.problems.length) return;
  log(`\nSkipped (${local.problems.length}):`);
  for (const problem of local.problems)
    log(`  ${problem.path}: ${problem.reason}`);
};

const uploadImage = async (api: Api, productId: string, image: ImageFile) => {
  const ticket = await api.post<UploadTicket>(
    `/products/${productId}/image/uploads`,
    {
      contentType: image.contentType,
      sizeBytes: image.sizeBytes,
    },
  );
  await api.uploadFile(ticket.uploadUrl, ticket.headers, image.path);
  await api.put(`/products/${productId}/image`, { uploadId: ticket.uploadId });
};

/** `POST /products` creates it active, so switch it off straight away, trying a few times. */
const deactivate = async (api: Api, productId: string) => {
  for (let attempt = 1; ; attempt++) {
    try {
      await api.patch(`/products/${productId}`, { active: false });
      return;
    } catch (error) {
      if (error instanceof SessionEndedError || attempt === 3) throw error;
    }
  }
};

/** Runs the plan. New products stay active only with --active. Returns whether anything failed. */
const runImport = async (
  api: Api,
  plan: ImportPlan,
  active: boolean,
): Promise<boolean> => {
  const failures: string[] = [];
  const stillActive: string[] = [];
  let categoriesCreated = 0;
  let productsCreated = 0;
  let variantsAdded = 0;
  let imagesUploaded = 0;
  const total = plan.categories.reduce(
    (sum, category) => sum + category.create.length + category.update.length,
    0,
  );
  let done = 0;
  const step = (text: string) => log(`[${++done}/${total}] ${text}`);

  try {
    for (const category of plan.categories) {
      let categoryId = category.existingId;
      if (!categoryId) {
        try {
          categoryId = (
            await api.post<CategoryResponse>("/categories", {
              name: category.name,
            })
          ).id;
          categoriesCreated++;
          log(`Created category ${category.name}`);
        } catch (error) {
          if (error instanceof SessionEndedError) throw error;
          failures.push(
            `Category ${category.name} (and its ${category.create.length} products): ${(error as Error).message}`,
          );
          done += category.create.length + category.update.length;
          continue;
        }
      }
      for (const product of category.create) {
        const label = `${category.name} / ${product.name}`;
        let productId: string;
        try {
          productId = (
            await api.post<ProductResponse>("/products", {
              categoryId,
              name: product.name,
              variants: product.variants.map(variantBody),
            })
          ).id;
          productsCreated++;
        } catch (error) {
          if (error instanceof SessionEndedError) throw error;
          step(`${label}: FAILED`);
          failures.push(`${label}: ${(error as Error).message}`);
          continue;
        }
        if (!active) {
          try {
            await deactivate(api, productId);
          } catch (error) {
            stillActive.push(
              `${label} (${productId}): ${(error as Error).message}`,
            );
            if (error instanceof SessionEndedError) throw error;
          }
        }
        try {
          await uploadImage(api, productId, product.image);
          imagesUploaded++;
          step(`${label}: created, image uploaded`);
        } catch (error) {
          if (error instanceof SessionEndedError) throw error;
          step(`${label}: created, IMAGE FAILED`);
          failures.push(
            `${label} (image; run again to retry): ${(error as Error).message}`,
          );
        }
      }
      for (const {
        productId,
        product,
        addVariants,
        addImage,
      } of category.update) {
        const label = `${category.name} / ${product.name}`;
        const added: string[] = [];
        let failed = false;
        for (const variant of addVariants) {
          try {
            await api.post(
              `/products/${productId}/variants`,
              variantBody(variant),
            );
            variantsAdded++;
            added.push(variant.label);
          } catch (error) {
            if (error instanceof SessionEndedError) throw error;
            failed = true;
            failures.push(
              `${label} (size ${variant.label}): ${(error as Error).message}`,
            );
          }
        }
        if (addImage) {
          try {
            await uploadImage(api, productId, product.image);
            imagesUploaded++;
            added.push("image");
          } catch (error) {
            if (error instanceof SessionEndedError) throw error;
            failed = true;
            failures.push(`${label} (image): ${(error as Error).message}`);
          }
        }
        step(
          `${label}: added ${added.join(", ") || "nothing"}${failed ? ", SOME FAILED" : ""}`,
        );
      }
    }
  } catch (error) {
    failures.push((error as Error).message);
    log(`\nStopped: ${(error as Error).message}`);
  }

  log(
    `\nDone: ${categoriesCreated} categories created, ${productsCreated} products created, ${variantsAdded} variants added to existing products, ${imagesUploaded} images uploaded.`,
  );
  if (stillActive.length) {
    log(
      `\nThese products were created but are still ACTIVE (switch them off in the CRM):`,
    );
    for (const line of stillActive) log(`  ${line}`);
  }
  if (failures.length) {
    log(
      `\nFailed (${failures.length}); running the import again retries these:`,
    );
    for (const line of failures) log(`  ${line}`);
  }
  return failures.length > 0 || stillActive.length > 0;
};

main().catch((error) => {
  console.error(
    error instanceof ApiError || error instanceof Error
      ? `Error: ${error.message}`
      : error,
  );
  process.exit(1);
});
