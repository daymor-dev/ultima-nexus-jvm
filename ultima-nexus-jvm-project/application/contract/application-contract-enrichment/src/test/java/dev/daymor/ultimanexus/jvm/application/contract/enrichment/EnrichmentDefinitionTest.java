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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The limits and the privacy allow-list of a definition.
 */
@DisplayName("EnrichmentDefinition")
class EnrichmentDefinitionTest {

    /** A field the tests declare. */
    private static final String TITLE = "title";

    /** Another field the tests declare. */
    private static final String ARTIST = "artist";

    /** A valid name. */
    private static final String NAME = "track-tags";

    @Test
    @DisplayName("should default to safe limits and no field")
    void shouldDefaultToSafeLimitsWhenOnlyTheNameIsGiven() {

        final EnrichmentDefinition definition = EnrichmentDefinition.of(NAME, 1);

        assertThat(definition.fields()).isEmpty();
        assertThat(definition.batchSize()).isEqualTo(EnrichmentDefinition.DEFAULT_BATCH_SIZE);
        assertThat(definition.maxBatchesPerRun()).isEqualTo(EnrichmentDefinition.DEFAULT_BATCHES_PER_RUN);
        assertThat(definition.maxFieldChars()).isEqualTo(EnrichmentDefinition.DEFAULT_FIELD_CHARS);
    }

    @Test
    @DisplayName("should refuse a value above its ceiling instead of clamping it")
    void shouldRefuseValueAboveItsCeiling() {

        final EnrichmentDefinition definition = EnrichmentDefinition.of(NAME, 1);

        assertThatThrownBy(() -> definition.withBatchSize(EnrichmentDefinition.MAX_BATCH_SIZE + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxBatchesPerRun(EnrichmentDefinition.MAX_BATCHES_PER_RUN + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxFieldChars(EnrichmentDefinition.MAX_FIELD_CHARS + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withBatchSize(0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should refuse a name outside the allowed characters")
    void shouldRefuseNameThatCouldBreakPathOrKey() {

        assertThatThrownBy(() -> EnrichmentDefinition.of("a/b", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EnrichmentDefinition.of("", 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> EnrichmentDefinition.of("x".repeat(EnrichmentDefinition.MAX_NAME_LENGTH + 1), 1))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should refuse a field named id, which is the row identifier of the data block")
    void shouldRefuseTheReservedFieldName() {

        final EnrichmentDefinition definition = EnrichmentDefinition.of(NAME, 1);

        assertThatThrownBy(() -> definition.withFields("id")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withFields("bad name")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should keep the declared fields once each, in order")
    void shouldKeepTheFieldsOnceInOrder() {

        assertThat(EnrichmentDefinition.of(NAME, 1).withFields(TITLE, ARTIST, TITLE).fields()).containsExactly(TITLE,
            ARTIST);
    }

    @Test
    @DisplayName("should refuse a prompt version below one")
    void shouldRefusePromptVersionBelowOne() {

        assertThatThrownBy(() -> EnrichmentDefinition.of(NAME, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("should refuse a context limit above its ceiling")
    void shouldRefuseContextLimitAboveItsCeiling() {

        final EnrichmentDefinition definition = EnrichmentDefinition.of(NAME, 1);

        assertThatThrownBy(() -> definition.withMaxContextRows(EnrichmentDefinition.MAX_CONTEXT_ROWS + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxContextChars(EnrichmentDefinition.MAX_CONTEXT_CHARS + 1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> definition.withMaxContextRows(0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(definition.maxContextRows()).isEqualTo(EnrichmentDefinition.DEFAULT_CONTEXT_ROWS);
        assertThat(definition.maxContextChars()).isEqualTo(EnrichmentDefinition.DEFAULT_CONTEXT_CHARS);
    }

    @Test
    void shouldDeclareTheSourceTenantScopedWhenAsked() {

        final EnrichmentDefinition definition = EnrichmentDefinition.of("note-tags", 1).withFields("body");

        assertThat(definition.tenantScoped()).isFalse();
        assertThat(definition.withTenantScope().withModel("small").tenantScoped()).isTrue();
    }
}
