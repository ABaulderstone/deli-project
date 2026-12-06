package com.deli.backend.config.seeder;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.product.ProductImageService;
import com.deli.backend.product.dtos.AttachImageRequest;
import com.deli.backend.product.dtos.CreateImageUploadRequest;
import com.deli.backend.product.dtos.ImageUploadResponse;
import com.deli.backend.product.entities.Product;

/**
 * Sample product images for local development, run by {@link DevCatalogSeeder} after
 * {@link ProductSeeder}. Each image is drawn on the fly (a coloured card with the product's name, so
 * there are no image files to ship or license) and goes through the real two-step upload: an upload
 * URL from {@link ProductImageService#createUpload}, a plain HTTP {@code PUT} to Azurite (the
 * browser's step), then {@link ProductImageService#attach}, which checks, processes and publishes it.
 *
 * <p>About half the products get an image, so the CRM's thumbnails and placeholders both show.
 * Edge cases on purpose: one image has alt text and the rest don't (the storefront falls back to the
 * product name), "Kalamata Olives" is a transparent PNG (kept as PNG), "Sourdough Loaf" is an opaque
 * PNG (re-encoded as JPEG), "Prosciutto di Parma" is larger than the 2400 px limit (scaled down),
 * "Extra Virgin Olive Oil" is portrait, and the inactive "Truffle Salt" and "Panettone" (in the
 * inactive "Seasonal" category) have images that the public catalog must not show.
 */
@Component
@Profile("dev")
public class ProductImageSeeder {

    enum Format {
        JPEG("image/jpeg"), PNG("image/png"), TRANSPARENT_PNG("image/png");

        final String contentType;

        Format(String contentType) {
            this.contentType = contentType;
        }
    }

    /** One sample image: which product, how it's encoded, its size, and optional alt text. */
    record SeedImage(String productName, Format format, int width, int height, String altText) {
    }

    static final List<SeedImage> IMAGES = List.of(
            new SeedImage("Brie de Meaux", Format.JPEG, 1600, 1200,
                    "A wedge of Brie de Meaux showing its bloomy white rind"),
            new SeedImage("Comté 24 Month", Format.JPEG, 1600, 1200, null),
            new SeedImage("Prosciutto di Parma", Format.JPEG, 3200, 2400, null),
            new SeedImage("Finocchiona", Format.JPEG, 1200, 1200, null),
            new SeedImage("Kalamata Olives", Format.TRANSPARENT_PNG, 1200, 1200, null),
            new SeedImage("Sourdough Loaf", Format.PNG, 1600, 1200, null),
            new SeedImage("Extra Virgin Olive Oil", Format.JPEG, 1200, 1600, null),
            new SeedImage("Truffle Salt", Format.JPEG, 1600, 1200, null),
            new SeedImage("Panettone", Format.JPEG, 1600, 1200, null));

    /** A light and a dark shade per category, so the cards are easy to tell apart. */
    private static final Map<String, Color[]> PALETTES = Map.of(
            "cheese", new Color[] { new Color(0xF6D365), new Color(0xC98A1E) },
            "charcuterie", new Color[] { new Color(0xE8837E), new Color(0x8E2B2B) },
            "olives-antipasti", new Color[] { new Color(0xA8C66C), new Color(0x4A6A2A) },
            "bread-bakery", new Color[] { new Color(0xE9C79A), new Color(0x8A5A2B) },
            "pantry", new Color[] { new Color(0x9CC5D9), new Color(0x2E5C77) },
            "seasonal", new Color[] { new Color(0xD7A6E0), new Color(0x6A2E7A) });
    private static final Color[] FALLBACK_PALETTE = { new Color(0xDDDDDD), new Color(0x555555) };

    private final ProductImageService imageService;
    private final HttpClient http = HttpClient.newHttpClient();

    public ProductImageSeeder(ProductImageService imageService) {
        this.imageService = imageService;
    }

    /** Gives the products named in {@link #IMAGES} their image. Returns how many were added. */
    public int seed(List<Product> products) {
        Map<String, Product> byName = products.stream()
                .collect(Collectors.toMap(Product::getName, Function.identity()));
        for (SeedImage seed : IMAGES) {
            Product product = byName.get(seed.productName());
            if (product == null) {
                throw new IllegalStateException("No seeded product named '" + seed.productName() + "'");
            }
            byte[] file = draw(seed, product.getCategory().getSlug());
            ImageUploadResponse upload = imageService.createUpload(product.getId(),
                    new CreateImageUploadRequest(seed.format().contentType, (long) file.length));
            put(upload, file);
            imageService.attach(product.getId(), new AttachImageRequest(upload.uploadId(), seed.altText()));
        }
        return IMAGES.size();
    }

    /** The browser's step: PUT the file to the signed URL with every header the API asked for. */
    private void put(ImageUploadResponse upload, byte[] file) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(upload.uploadUrl()))
                .PUT(HttpRequest.BodyPublishers.ofByteArray(file));
        upload.headers().forEach(request::header);
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 201) {
                throw new IllegalStateException("Uploading a sample image to Blob Storage failed ("
                        + response.statusCode() + "): " + response.body());
            }
        } catch (IOException ex) {
            throw new UncheckedIOException("Could not upload a sample image. Is Azurite running (make up)?", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while uploading a sample image", ex);
        }
    }

    /** A gradient card with a "plate" and the product's name, encoded as the seed asks. */
    static byte[] draw(SeedImage seed, String categorySlug) {
        int w = seed.width();
        int h = seed.height();
        boolean transparent = seed.format() == Format.TRANSPARENT_PNG;
        Color[] palette = PALETTES.getOrDefault(categorySlug, FALLBACK_PALETTE);

        BufferedImage image = new BufferedImage(w, h,
                transparent ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int min = Math.min(w, h);

            if (!transparent) {
                // a cut-out (transparent) image has no background, only the plate
                g.setPaint(new GradientPaint(0, 0, palette[0], w, h, palette[1]));
                g.fillRect(0, 0, w, h);
            }

            int plate = (int) (min * 0.72);
            int px = (w - plate) / 2;
            int py = (h - plate) / 2;
            g.setColor(new Color(0, 0, 0, 50));
            g.fillOval(px + min / 60, py + min / 40, plate, plate); // shadow
            g.setColor(new Color(0xFAF7F2));
            g.fillOval(px, py, plate, plate);
            g.setColor(palette[1]);
            g.setStroke(new BasicStroke(min / 80f));
            int rim = min / 20;
            g.drawOval(px + rim, py + rim, plate - 2 * rim, plate - 2 * rim);

            drawCentred(g, seed.productName(), new Font(Font.SANS_SERIF, Font.BOLD, min / 14), palette[1], w,
                    h / 2 + min / 40, (int) (plate * 0.7));
            drawCentred(g, "sample image", new Font(Font.SANS_SERIF, Font.PLAIN, min / 34), Color.GRAY, w,
                    h / 2 + min / 9, plate);
        } finally {
            g.dispose();
        }

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            ImageIO.write(image, seed.format() == Format.JPEG ? "jpg" : "png", out);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return out.toByteArray();
    }

    /** Draws text centred on {@code baseline}, shrinking the font until it fits {@code maxWidth}. */
    private static void drawCentred(Graphics2D g, String text, Font font, Color color, int width, int baseline,
            int maxWidth) {
        Font sized = font;
        FontMetrics metrics = g.getFontMetrics(sized);
        while (metrics.stringWidth(text) > maxWidth && sized.getSize() > 8) {
            sized = sized.deriveFont(sized.getSize2D() * 0.9f);
            metrics = g.getFontMetrics(sized);
        }
        g.setFont(sized);
        g.setColor(color);
        g.drawString(text, (width - metrics.stringWidth(text)) / 2, baseline);
    }
}
