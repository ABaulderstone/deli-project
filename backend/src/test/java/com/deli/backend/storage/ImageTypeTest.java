package com.deli.backend.storage;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

import org.junit.jupiter.api.Test;

import com.deli.backend.common.TestImages;

class ImageTypeTest {

    @Test
    void detect_realFileHeaders_returnTheirType() {
        assertThat(ImageType.detect(TestImages.PNG)).contains(ImageType.PNG);
        assertThat(ImageType.detect(TestImages.JPEG)).contains(ImageType.JPEG);
        assertThat(ImageType.detect(TestImages.WEBP)).contains(ImageType.WEBP);
    }

    @Test
    void detect_otherBytes_returnsEmpty() {
        assertThat(ImageType.detect("<svg xmlns=\"http://www.w3.org/2000/svg\"/>".getBytes(StandardCharsets.UTF_8)))
                .isEmpty();
        assertThat(ImageType.detect("GIF89a......".getBytes(StandardCharsets.US_ASCII))).isEmpty();
        // RIFF but not WebP (a WAV file)
        assertThat(ImageType.detect("RIFF\0\0\0\0WAVEfmt ".getBytes(StandardCharsets.US_ASCII))).isEmpty();
    }

    @Test
    void detect_tooShortOrNull_returnsEmpty() {
        assertThat(ImageType.detect(Arrays.copyOf(TestImages.PNG, 4))).isEmpty();
        assertThat(ImageType.detect(new byte[0])).isEmpty();
        assertThat(ImageType.detect(null)).isEmpty();
    }

    @Test
    void fromContentType_ignoresCaseAndRejectsOthers() {
        assertThat(ImageType.fromContentType("IMAGE/JPEG")).contains(ImageType.JPEG);
        assertThat(ImageType.fromContentType("image/webp")).contains(ImageType.WEBP);
        assertThat(ImageType.fromContentType("image/gif")).isEmpty();
        assertThat(ImageType.fromContentType("image/svg+xml")).isEmpty();
    }
}
