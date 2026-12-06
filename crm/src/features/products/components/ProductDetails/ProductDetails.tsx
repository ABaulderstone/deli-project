import Badge from "../../../../ui/components/Badge/Badge";
import type { Product } from "../../types";
import { marginPercent } from "../../utils/decimal";
import { formatSize } from "../../utils/units";

interface ProductDetailsProps {
  product: Product;
}

const NONE = "—";

/** Read-only view of a product and its variants (staff view: includes wholesale and margin). */
export default function ProductDetails({ product }: ProductDetailsProps) {
  return (
    <div className="flex flex-col gap-6">
      <dl className="border-line bg-surface grid grid-cols-1 gap-4 rounded-xl border p-4 sm:grid-cols-3">
        <div>
          <dt className="text-xs font-medium">Category</dt>
          <dd className="text-heading flex flex-wrap items-center gap-2">
            {product.category.name}
            {!product.category.active && <Badge>Inactive category</Badge>}
          </dd>
        </div>
        <div>
          <dt className="text-xs font-medium">Slug</dt>
          <dd className="text-heading font-mono text-sm">/{product.slug}</dd>
        </div>
        <div>
          <dt className="text-xs font-medium">Status</dt>
          <dd>
            <Badge variant={product.active ? "success" : "neutral"}>
              {product.active ? "Active" : "Inactive"}
            </Badge>
          </dd>
        </div>
        <div className="sm:col-span-3">
          <dt className="text-xs font-medium">Description</dt>
          <dd className="text-heading text-sm whitespace-pre-line">
            {product.description ?? NONE}
          </dd>
        </div>
      </dl>

      <section aria-labelledby="variants-heading">
        <h2 id="variants-heading" className="mb-3 text-lg font-semibold">
          Sizes and prices
        </h2>
        <div className="border-line bg-surface overflow-x-auto rounded-xl border">
          <table className="w-full text-left text-sm">
            <thead className="border-line border-b text-xs">
              <tr>
                <th scope="col" className="px-4 py-2 font-medium">
                  Variant
                </th>
                <th scope="col" className="px-4 py-2 font-medium">
                  Size
                </th>
                <th scope="col" className="px-4 py-2 font-medium">
                  Price
                </th>
                <th scope="col" className="px-4 py-2 font-medium">
                  Wholesale
                </th>
                <th scope="col" className="px-4 py-2 font-medium">
                  Margin
                </th>
              </tr>
            </thead>
            <tbody className="divide-line divide-y">
              {product.variants.map((variant) => {
                const margin = marginPercent(
                  variant.price,
                  variant.wholesalePrice,
                );
                return (
                  <tr key={variant.id}>
                    <th
                      scope="row"
                      className="text-heading px-4 py-2 font-medium"
                    >
                      {variant.label}
                    </th>
                    <td className="px-4 py-2">
                      {formatSize(variant.unitSize, variant.unitSizeUom) ??
                        NONE}
                    </td>
                    <td className="px-4 py-2 tabular-nums">
                      {variant.price ?? NONE}
                    </td>
                    <td className="px-4 py-2 tabular-nums">
                      {variant.wholesalePrice ?? NONE}
                    </td>
                    <td className="px-4 py-2 tabular-nums">
                      {margin === null ? NONE : `${margin}%`}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
