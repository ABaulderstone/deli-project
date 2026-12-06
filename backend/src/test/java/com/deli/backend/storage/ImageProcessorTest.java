package com.deli.backend.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

import com.deli.backend.common.TestImages;
import com.deli.backend.storage.ImageProcessor.ProcessedImage;
import com.deli.backend.storage.ImageProcessor.UnusableImageException;

class ImageProcessorTest {

    private final ImageProcessor processor = new ImageProcessor(
            new ImageProperties(20 * 1024 * 1024, 25_000_000, 2400, 0.85f));

    private static boolean isMostlyRed(int rgb) {
        Color c = new Color(rgb);
        return c.getRed() > 200 && c.getBlue() < 60;
    }

    private static boolean isMostlyBlue(int rgb) {
        Color c = new Color(rgb);
        return c.getBlue() > 200 && c.getRed() < 60;
    }

    @Test
    void process_exifOrientation_rotatesUprightAndDropsAllMetadata() throws Exception {
        // 40×20, red left / blue right, tagged "rotate 90° clockwise"
        byte[] upload = TestImages.jpegWithExif(40, 20, 6, "GPS 34.9285S 138.6007E");
        assertThat(TestImages.contains(upload, "Exif")).isTrue();

        ProcessedImage result = processor.process(upload);

        assertThat(result.type()).isEqualTo(ImageType.JPEG);
        BufferedImage image = TestImages.decode(result.content());
        assertThat(image.getWidth()).isEqualTo(20);
        assertThat(image.getHeight()).isEqualTo(40);
        // rotated clockwise: the left (red) half is now on top
        assertThat(isMostlyRed(image.getRGB(10, 5))).isTrue();
        assertThat(isMostlyBlue(image.getRGB(10, 35))).isTrue();
        assertThat(TestImages.contains(result.content(), "Exif")).isFalse();
        assertThat(TestImages.contains(result.content(), "GPS")).isFalse();
    }

    @Test
    void process_largerThanMaxEdge_scalesDownKeepingTheAspectRatio() throws Exception {
        ProcessedImage result = processor.process(TestImages.jpeg(3000, 1500));

        assertThat(result.width()).isEqualTo(2400);
        assertThat(result.height()).isEqualTo(1200);
        BufferedImage image = TestImages.decode(result.content());
        assertThat(image.getWidth()).isEqualTo(2400);
        assertThat(image.getHeight()).isEqualTo(1200);
    }

    @Test
    void process_smallImage_isNotScaledUp() throws Exception {
        ProcessedImage result = processor.process(TestImages.jpeg(300, 200));

        assertThat(result.width()).isEqualTo(300);
        assertThat(result.height()).isEqualTo(200);
    }

    @Test
    void process_opaquePng_becomesJpeg() throws Exception {
        ProcessedImage result = processor.process(TestImages.png(50, 50, false));

        assertThat(result.type()).isEqualTo(ImageType.JPEG);
        assertThat(ImageType.detect(result.content())).contains(ImageType.JPEG);
    }

    @Test
    void process_transparentPng_staysPngWithItsTransparency() throws Exception {
        ProcessedImage result = processor.process(TestImages.png(50, 50, true));

        assertThat(result.type()).isEqualTo(ImageType.PNG);
        BufferedImage image = TestImages.decode(result.content());
        assertThat(image.getRGB(5, 5) >>> 24).isZero(); // transparent quarter
        assertThat(image.getRGB(45, 45) >>> 24).isEqualTo(0xFF);
    }

    @Test
    void process_webp_isDecodedAndStoredAsJpegOrPng() throws Exception {
        ProcessedImage result = processor.process(TestImages.WEBP);

        assertThat(result.type()).isIn(ImageType.JPEG, ImageType.PNG);
        assertThat(result.width()).isEqualTo(1);
        assertThat(result.height()).isEqualTo(1);
    }

    @Test
    void process_tooManyPixels_isRejectedFromTheHeaderWithoutDecoding() {
        // claims 10000 × 10000 (100 megapixels, ~400 MB decoded) in a 33-byte file
        byte[] bomb = TestImages.pngHeaderClaiming(10_000, 10_000);

        assertThatThrownBy(() -> processor.process(bomb))
                .isInstanceOf(UnusableImageException.class)
                .hasMessage("the image is 100.0 megapixels; the most allowed is 25.0");
    }

    @Test
    void process_validSignatureButCorruptData_isUnusable() {
        byte[] corrupt = new byte[64];
        System.arraycopy(TestImages.JPEG, 0, corrupt, 0, 4);
        System.arraycopy("not really a jpeg".getBytes(StandardCharsets.US_ASCII), 0, corrupt, 4, 17);

        assertThatThrownBy(() -> processor.process(corrupt))
                .isInstanceOf(UnusableImageException.class)
                .hasMessage("the uploaded file could not be read as an image");
    }
}
