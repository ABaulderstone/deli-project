import { faImage } from "@fortawesome/free-solid-svg-icons";
import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import { useState } from "react";
import type { ProductImage } from "../../types";

type ThumbnailSize = "sm" | "lg";

const sizeClasses: Record<ThumbnailSize, string> = {
  sm: "h-12 w-12",
  lg: "h-48 w-48",
};
const pixels: Record<ThumbnailSize, number> = { sm: 48, lg: 192 };

interface ProductThumbnailProps {
  image: ProductImage | null;
  /**
   * The image's alt text. Pass "" when it's decorative, e.g. next to the product's name in a list,
   * so screen readers don't hear the name twice.
   */
  alt: string;
  size: ThumbnailSize;
}

/**
 * A product's image, fitted whole inside a square, or a placeholder when it has none. If the image fails
 * to load (deleted blob, storage unreachable) the placeholder takes its place, saying so.
 */
export default function ProductThumbnail({
  image,
  alt,
  size,
}: ProductThumbnailProps) {
  // remembered per URL, so a replaced image gets a fresh try
  const [failedUrl, setFailedUrl] = useState<string | null>(null);
  const box = `${sizeClasses[size]} border-line bg-page shrink-0 overflow-hidden rounded-lg border`;

  if (image && image.url !== failedUrl) {
    return (
      <img
        src={image.url}
        alt={alt}
        width={pixels[size]}
        height={pixels[size]}
        loading="lazy"
        decoding="async"
        onError={() => setFailedUrl(image.url)}
        className={`${box} object-contain mix-blend-multiply`}
      />
    );
  }

  const label = image ? "Image unavailable" : "No image";
  const a11y =
    alt === "" ? { "aria-hidden": true } : { role: "img", "aria-label": label };
  return (
    <div
      {...a11y}
      className={`${box} text-body/60 flex flex-col items-center justify-center gap-1`}
    >
      <FontAwesomeIcon
        icon={faImage}
        className={size === "lg" ? "text-3xl" : "text-base"}
      />
      {size === "lg" && <span className="text-xs">{label}</span>}
    </div>
  );
}
