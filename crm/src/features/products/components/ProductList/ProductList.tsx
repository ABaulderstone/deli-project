import { Link } from "react-router";
import Badge from "../../../../ui/components/Badge/Badge";
import type { Product } from "../../types";
import ProductThumbnail from "../ProductThumbnail/ProductThumbnail";

interface ProductListProps {
  /** already sorted by the backend (sort order, then name) */
  products: Product[];
}

const variantSummary = (product: Product) =>
  product.variants.length === 1
    ? "1 variant"
    : `${product.variants.length} variants`;

export default function ProductList({ products }: ProductListProps) {
  return (
    <ul
      aria-label="Products"
      className="border-line bg-surface divide-line divide-y rounded-xl border"
    >
      {products.map((product) => (
        <li
          key={product.id}
          className="flex flex-wrap items-center gap-x-4 gap-y-2 px-4 py-3"
        >
          {/* decorative: the product's name is the link right next to it */}
          <ProductThumbnail image={product.image} alt="" size="sm" />
          <div className="min-w-0 flex-1">
            <Link
              to={`/products/${product.id}`}
              className="text-heading focus-visible:ring-accent/40 block truncate rounded font-medium underline-offset-4 hover:underline focus-visible:ring-2 focus-visible:outline-none"
            >
              {product.name}
            </Link>
            <p className="truncate text-xs">
              {product.category.name}
              {!product.category.active && " (inactive category)"} ·{" "}
              {variantSummary(product)}
            </p>
          </div>
          <Badge variant={product.active ? "success" : "neutral"}>
            {product.active ? "Active" : "Inactive"}
          </Badge>
        </li>
      ))}
    </ul>
  );
}
