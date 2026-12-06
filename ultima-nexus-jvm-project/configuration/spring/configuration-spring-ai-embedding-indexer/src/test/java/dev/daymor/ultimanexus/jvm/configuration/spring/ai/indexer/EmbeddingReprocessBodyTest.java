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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.indexer;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a reprocess body turns into: one way to name the rows.
 */
@DisplayName("EmbeddingReprocessBody")
class EmbeddingReprocessBodyTest {

    /** A row. */
    private static final String ROW = "42";

    @Test
    @DisplayName("should ask for the named rows or for a page of all rows with its cursor")
    void shouldAskForNamedRowsOrOnePage() {

        assertThat(new EmbeddingReprocessBody(List.of(ROW), null, null).toRequest())
            .contains(EmbeddingReprocessRequest.ofIds(List.of(ROW)));
        assertThat(new EmbeddingReprocessBody(null, true, null).toRequest())
            .contains(EmbeddingReprocessRequest.all(null));
        assertThat(new EmbeddingReprocessBody(null, true, ROW).toRequest())
            .contains(EmbeddingReprocessRequest.all(ROW));
    }

    @Test
    @DisplayName("should refuse a body that names no rows, both ways, a null id, or a cursor without all rows")
    void shouldRefuseBodyThatDoesNotNameTheRowsInOneWay() {

        assertThat(new EmbeddingReprocessBody(null, null, null).toRequest()).isEmpty();
        assertThat(new EmbeddingReprocessBody(List.of(), null, null).toRequest()).isEmpty();
        assertThat(new EmbeddingReprocessBody(List.of(ROW), true, null).toRequest()).isEmpty();
        assertThat(new EmbeddingReprocessBody(Arrays.asList(ROW, null), null, null).toRequest()).isEmpty();
        assertThat(new EmbeddingReprocessBody(null, false, ROW).toRequest()).isEmpty();
        assertThat(new EmbeddingReprocessBody(List.of(ROW), null, ROW).toRequest()).isEmpty();
    }
}
