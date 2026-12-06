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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The limits and the identity of a definition, and the shape of a row version.
 */
@DisplayName("EmbeddingDefinition")
class EmbeddingDefinitionTest {

    /** A valid name. */
    private static final String NAME = "tracks";

    /** A batch size. */
    private static final int BATCH = 10;

    /** A number of batches per run. */
    private static final int BATCHES = 3;

    /** A text bound. */
    private static final int CHARS = 100;

    /** A page size. */
    private static final int PAGE = 20;

    @Test
    @DisplayName("should default to bounded limits")
    void shouldDefaultToBoundedLimitsWhenOnlyTheNameIsGiven() {

        final EmbeddingDefinition definition = EmbeddingDefinition.of(NAME, 1);

        assertThat(definition.batchSize()).isEqualTo(EmbeddingDefinition.DEFAULT_BATCH_SIZE);
        assertThat(definition.maxBatchesPerRun()).isEqualTo(EmbeddingDefinition.DEFAULT_BATCHES_PER_RUN);
        assertThat(definition.maxTextChars()).isEqualTo(EmbeddingDefinition.DEFAULT_TEXT_CHARS);
        assertThat(definition.pageSize()).isEqualTo(EmbeddingDefinition.DEFAULT_PAGE_SIZE);
    }

    @Test
    @DisplayName("should refuse a value outside its range instead of clamping it")
    void shouldRefuseValueOutsideItsRange() {

        final EmbeddingDefinition definition = EmbeddingDefinition.of(NAME, 1);

        assertThatThrownBy(() -> definition.withBatchSize(EmbeddingDefinition.MAX_BATCH_SIZE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxBatchesPerRun(EmbeddingDefinition.MAX_BATCHES_PER_RUN + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxTextChars(EmbeddingDefinition.MAX_TEXT_CHARS + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withPageSize(EmbeddingDefinition.MAX_PAGE_SIZE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withBatchSize(0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EmbeddingDefinition.of(NAME, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should refuse a name that could break a path, a schedule name or a metadata value")
    void shouldRefuseNameOutsideTheAllowedCharacters() {

        assertThatThrownBy(() -> EmbeddingDefinition.of("a/b", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EmbeddingDefinition.of("", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EmbeddingDefinition.of("x".repeat(EmbeddingDefinition.MAX_NAME_LENGTH + 1), 1))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should keep every other value when one limit changes")
    void shouldKeepOtherValuesWhenOneLimitChanges() {

        final EmbeddingDefinition definition = EmbeddingDefinition.of(NAME, 2)
            .withBatchSize(BATCH)
            .withMaxBatchesPerRun(BATCHES)
            .withMaxTextChars(CHARS);

        assertThat(definition.withPageSize(PAGE))
            .isEqualTo(new EmbeddingDefinition(NAME, 2, BATCH, BATCHES, CHARS, PAGE, false));
    }

    @Test
    @DisplayName("should refuse an identifier or a version that cannot travel in a job or a metadata value")
    void shouldRefuseIdOrVersionOutsideTheirPattern() {

        assertThat(new RowVersion("4f6c1e0a-0d0b", "2026-11-13T10:15:30Z").version()).endsWith("Z");
        assertThatThrownBy(() -> new RowVersion("a,b", "1")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RowVersion("a", "two words")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RowVersion("a", "")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RowVersion("x".repeat(RowVersion.MAX_LENGTH + 1), "1"))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldDeclareTheCollectionTenantScopedWhenAsked() {

        assertThat(EmbeddingDefinition.of(NAME, 1).tenantScoped()).isFalse();
        assertThat(EmbeddingDefinition.of(NAME, 1).withTenantScope().withBatchSize(BATCH).tenantScoped()).isTrue();
    }
}
