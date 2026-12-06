package com.deli.backend.auth.mfa;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Base64;

import org.junit.jupiter.api.Test;

class MfaSecretCipherTest {

    private static MfaSecretCipher cipher(String key) {
        return new MfaSecretCipher(new MfaProperties(key, "Deli CRM", null));
    }

    private static final String KEY = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void encryptThenDecrypt_returnsTheSecret_withADifferentCiphertextEachTime() {
        MfaSecretCipher cipher = cipher(KEY);
        byte[] secret = "a-twenty-byte-secret".getBytes();

        byte[] first = cipher.encrypt(secret);
        byte[] second = cipher.encrypt(secret);

        assertThat(cipher.decrypt(first)).isEqualTo(secret);
        assertThat(first).isNotEqualTo(second); // random IV
        assertThat(new String(first)).doesNotContain(new String(secret));
    }

    @Test
    void decrypt_tamperedValue_fails() {
        MfaSecretCipher cipher = cipher(KEY);
        byte[] stored = cipher.encrypt("secret".getBytes());
        stored[stored.length - 1] ^= 1;

        assertThatThrownBy(() -> cipher.decrypt(stored)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void decrypt_withAnotherKey_fails() {
        byte[] stored = cipher(KEY).encrypt("secret".getBytes());
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;

        assertThatThrownBy(() -> cipher(Base64.getEncoder().encodeToString(otherKey)).decrypt(stored))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void constructor_keyNot32Bytes_failsAtStartup() {
        assertThatThrownBy(() -> cipher(Base64.getEncoder().encodeToString(new byte[16])))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }
}
