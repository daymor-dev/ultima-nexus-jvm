/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RunHandle}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RunHandleTest {

    /** A collection name. */
    private static final String DOCS = "docs";

    /** When the run started. */
    private static final Instant START = Instant.parse("2026-11-18T10:00:00.123Z");

    private static String wire(final String text) {

        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    void shouldReadBackWhatItWrote() {

        final RunHandle handle = new RunHandle(RunHandle.ENRICHMENT, "track-tags", START, 7);

        assertThat(RunHandle.decode(handle.encode())).contains(handle);
    }

    @Test
    void shouldWriteUrlSafeTextWithoutPaddingForNameWithColons() {

        final String text = new RunHandle(RunHandle.SCHEDULE, "ai-enrichment-sweep:track-tags", START, 0).encode();

        assertThat(text).matches("[A-Za-z0-9_-]+");
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "!!!", "not-a-handle", "AAAA"
    })
    void shouldReadNothingFromTextThatIsNotHandle(final String text) {

        assertThat(RunHandle.decode(text)).isEmpty();
    }

    @Test
    void shouldReadNothingFromTextThatIsTooLong() {

        assertThat(RunHandle.decode("A".repeat(RunHandle.MAX_LENGTH + 1))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "2|ENRICHMENT|a|1|1", "1|enrichment|a|1|1", "1|ENRICHMENT|a b|1|1", "1|ENRICHMENT|a|1|1001",
        "1|ENRICHMENT|a|-1|1", "1|ENRICHMENT||1|1", "1|ENRICHMENT|a|99999999999999999|1", "1|ENRICHMENT|a|1|1|x"
    })
    void shouldReadNothingFromHandleOutsideTheAcceptedShape(final String wire) {

        assertThat(RunHandle.decode(wire(wire))).isEmpty();
    }

    @Test
    void shouldRefuseBatchCountBeyondTheBound() {

        assertThatThrownBy(() -> new RunHandle(RunHandle.EMBEDDING, DOCS, START, RunHandle.MAX_BATCHES + 1))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseKindOrNameOutsideTheAcceptedCharacters() {

        assertThatThrownBy(() -> new RunHandle("enrichment", DOCS, START, 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RunHandle(RunHandle.ENRICHMENT, "../docs", START, 1))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
