import {
  faArrowUpFromBracket,
  faPen,
  faTrash,
} from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import Button from "../../../../ui/components/Button/Button";
import { textLinkClasses } from "../../../../ui/styles/link";
import type { Product } from "../../types";
import ProductThumbnail from "../ProductThumbnail/ProductThumbnail";

interface ProductImageCardProps {
  product: Product;
  onUpload: () => unknown;
  onEditAltText: () => unknown;
  onRemove: () => unknown;
}

/** The product's image (or a placeholder) with its alt text and the actions for it. */
export default function ProductImageCard({
  product,
  onUpload,
  onEditAltText,
  onRemove,
}: ProductImageCardProps) {
  const { image } = product;

  return (
    <div className="border-line bg-surface flex flex-wrap items-start gap-4 rounded-xl border p-4">
      <ProductThumbnail
        image={image}
        alt={image?.altText ?? product.name}
        size="lg"
      />
      <div className="flex min-w-0 flex-1 flex-col gap-3 text-sm">
        {image ? (
          <>
            <dl>
              <dt className="text-heading font-medium">Alt text</dt>
              <dd>
                {image.altText ?? (
                  <span className="italic">
                    None: the storefront uses the product name, “{product.name}
                    ”.
                  </span>
                )}
              </dd>
            </dl>
            <a
              href={image.url}
              target="_blank"
              rel="noreferrer"
              className={`${textLinkClasses} self-start`}
            >
              Open full size
            </a>
          </>
        ) : (
          <p>
            No image yet. Upload a photo: large photos are resized, turned the
            right way up and have their location data removed.
          </p>
        )}
        <div className="flex flex-wrap gap-2">
          <Button variant="secondary" onClick={onUpload}>
            <FontAwesomeIcon icon={faArrowUpFromBracket} className="mr-2" />
            {image ? "Replace image" : "Upload image"}
          </Button>
          {image && (
            <>
              <Button variant="secondary" onClick={onEditAltText}>
                <FontAwesomeIcon icon={faPen} className="mr-2" />
                Edit alt text
              </Button>
              <Button variant="secondary" onClick={onRemove}>
                <FontAwesomeIcon icon={faTrash} className="mr-2" />
                Remove image
              </Button>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
