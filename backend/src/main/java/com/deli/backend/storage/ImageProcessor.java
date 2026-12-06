package com.deli.backend.storage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import java.util.concurrent.Semaphore;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

import org.springframework.stereotype.Component;

import net.coobird.thumbnailator.Thumbnails;

/**
 * Turns an uploaded file into the image that gets published:
 * <ol>
 * <li>rotated upright from its EXIF orientation (phones store rotation as a tag, not in the pixels);</li>
 * <li>scaled down to fit {@code maxEdge} (never up);</li>
 * <li>re-encoded, which drops every piece of metadata (EXIF, GPS, camera, XMP, comments): a JPEG,
 * or a PNG when the image really has transparent pixels.</li>
 * </ol>
 * WebP uploads come out as JPEG or PNG too: the storefront build makes its own WebP/AVIF sizes.
 *
 * <p>Decoding needs memory proportional to the pixel count, so the size is read from the header
 * and checked against {@code maxPixels} first, and only one image is processed at a time.
 */
@Component
public class ImageProcessor {

    /** One at a time: a 25-megapixel decode needs ~100 MB of heap, and the container is small. */
    private final Semaphore permits = new Semaphore(1);
    private final ImageProperties properties;

    public ImageProcessor(ImageProperties properties) {
        this.properties = properties;
    }

    /** The published bytes and their format (JPEG or PNG). */
    public record ProcessedImage(byte[] content, ImageType type, int width, int height) {
    }

    /** The file can't be used; the message is safe to show to staff. */
    public static class UnusableImageException extends Exception {
        public UnusableImageException(String message) {
            super(message);
        }

        public UnusableImageException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    public ProcessedImage process(byte[] file) throws UnusableImageException {
        checkPixelCount(file);
        permits.acquireUninterruptibly();
        try {
            BufferedImage image = decodeUpright(file);
            image = fitWithinMaxEdge(image);
            boolean transparent = hasTransparentPixels(image);
            byte[] content = transparent ? encodePng(image) : encodeJpeg(toRgb(image));
            return new ProcessedImage(content, transparent ? ImageType.PNG : ImageType.JPEG, image.getWidth(),
                    image.getHeight());
        } catch (IOException | RuntimeException ex) {
            throw new UnusableImageException("the uploaded file could not be read as an image", ex);
        } finally {
            permits.release();
        }
    }

    /** Reads width and height from the header only. */
    private void checkPixelCount(byte[] file) throws UnusableImageException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new UnusableImageException("the uploaded file could not be read as an image");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (pixels > properties.maxPixels()) {
                    throw new UnusableImageException("the image is " + megapixels(pixels)
                            + " megapixels; the most allowed is " + megapixels(properties.maxPixels()));
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException ex) {
            throw new UnusableImageException("the uploaded file could not be read as an image", ex);
        }
    }

    /** Thumbnailator applies the EXIF orientation while reading. */
    private static BufferedImage decodeUpright(byte[] file) throws IOException {
        return Thumbnails.of(new ByteArrayInputStream(file)).scale(1.0).useExifOrientation(true)
                .asBufferedImage();
    }

    private BufferedImage fitWithinMaxEdge(BufferedImage image) throws IOException {
        int max = properties.maxEdge();
        if (image.getWidth() <= max && image.getHeight() <= max) {
            return image;
        }
        return Thumbnails.of(image).size(max, max).keepAspectRatio(true).asBufferedImage();
    }

    private static boolean hasTransparentPixels(BufferedImage image) {
        if (!image.getColorModel().hasAlpha()) {
            return false;
        }
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getRGB(x, y) >>> 24) != 0xFF) {
                    return true;
                }
            }
        }
        return false;
    }

    /** JPEG has no alpha channel, and ImageIO's writer rejects images that have one. */
    private static BufferedImage toRgb(BufferedImage image) {
        if (image.getType() == BufferedImage.TYPE_INT_RGB) {
            return image;
        }
        BufferedImage rgb = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_RGB);
        var graphics = rgb.createGraphics();
        try {
            graphics.drawImage(image, 0, 0, java.awt.Color.WHITE, null);
        } finally {
            graphics.dispose();
        }
        return rgb;
    }

    private byte[] encodeJpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream output = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(output);
            ImageWriteParam param = writer.getDefaultWriteParam();
            param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            param.setCompressionQuality(properties.jpegQuality());
            // no metadata argument: the writer emits a bare JFIF header, nothing from the upload
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] encodePng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        if (!ImageIO.write(image, "png", out)) {
            throw new IOException("No PNG writer");
        }
        return out.toByteArray();
    }

    private static String megapixels(long pixels) {
        return String.format("%.1f", pixels / 1_000_000.0);
    }
}
