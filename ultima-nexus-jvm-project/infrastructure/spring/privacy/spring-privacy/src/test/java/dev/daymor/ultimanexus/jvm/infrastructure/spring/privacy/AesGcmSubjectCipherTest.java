/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectKey;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AesGcmSubjectCipher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AesGcmSubjectCipherTest {

    /** The value standing in for a personal field. */
    private static final String PLAINTEXT = "alice@example.com";

    /** A base64 character the tamper test flips away from. */
    private static final char BASE_CHAR = 'A';

    /** The base64 character the tamper test flips to. */
    private static final char OTHER_CHAR = 'B';

    /** How much of the stored form a truncation test keeps. */
    private static final int TRUNCATED_LENGTH = 8;

    /** The cipher under test. */
    private final AesGcmSubjectCipher cipher = new AesGcmSubjectCipher();

    /** Generates the keys the tests encrypt under. */
    private final SubjectKeyGenerator generator = new SubjectKeyGenerator();

    @Test
    void shouldReadBackWhatItEncryptedUnderTheSameKey() {

        final SubjectKey key = generator.generate();

        final String stored = cipher.encrypt(PLAINTEXT, key);

        assertThat(cipher.decrypt(stored, key)).contains(PLAINTEXT);
    }

    @Test
    void shouldNotRevealThePlaintextInTheStoredForm() {

        final SubjectKey key = generator.generate();

        final String stored = cipher.encrypt(PLAINTEXT, key);

        assertThat(stored).doesNotContain(PLAINTEXT).doesNotContain("alice");
    }

    @Test
    void shouldProduceDifferentCiphertextEachTimeSoNoIvIsReused() {

        final SubjectKey key = generator.generate();

        final String first = cipher.encrypt(PLAINTEXT, key);
        final String second = cipher.encrypt(PLAINTEXT, key);

        assertThat(first).isNotEqualTo(second);
        assertThat(cipher.decrypt(first, key)).contains(PLAINTEXT);
        assertThat(cipher.decrypt(second, key)).contains(PLAINTEXT);
    }

    @Test
    void shouldNotReadValueWithAnotherSubjectsKey() {

        final SubjectKey mine = generator.generate();
        final SubjectKey theirs = generator.generate();

        final String stored = cipher.encrypt(PLAINTEXT, mine);

        assertThat(cipher.decrypt(stored, theirs)).isEmpty();
    }

    @Test
    void shouldNotReadValueAfterTheKeyWasReplaced() {

        final SubjectKey destroyed = generator.generate();
        final String stored = cipher.encrypt(PLAINTEXT, destroyed);

        final Optional<String> readable = cipher.decrypt(stored, generator.generate());

        assertThat(readable).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenCiphertextIsTruncated() {

        final SubjectKey key = generator.generate();
        final String stored = cipher.encrypt(PLAINTEXT, key);

        assertThat(cipher.decrypt(stored.substring(0, TRUNCATED_LENGTH), key)).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenCiphertextIsNotEncodedAtAll() {

        assertThat(cipher.decrypt("not base64 at all !!", generator.generate())).isEmpty();
    }

    @Test
    void shouldDetectTamperedCiphertext() {

        final SubjectKey key = generator.generate();
        final String stored = cipher.encrypt(PLAINTEXT, key);
        final int flipAt = stored.length() - 2;
        final char flipped = flipChar(stored.charAt(flipAt));
        final String tampered = stored.substring(0, flipAt) + flipped + stored.substring(flipAt + 1);

        assertThat(cipher.decrypt(tampered, key)).isEmpty();
    }

    @Test
    void shouldEncryptAnEmptyValue() {

        final SubjectKey key = generator.generate();

        assertThat(cipher.decrypt(cipher.encrypt("", key), key)).contains("");
    }

    @Test
    void shouldPreserveNonAsciiCharacters() {

        final SubjectKey key = generator.generate();
        final String japanese = "東京都渋谷区";

        assertThat(cipher.decrypt(cipher.encrypt(japanese, key), key)).contains(japanese);
    }

    private static char flipChar(final char original) {

        if (original == BASE_CHAR) {

            return OTHER_CHAR;
        }
        return BASE_CHAR;
    }
}
