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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiMetaConfig} and its nested
 * sub-records.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiMetaConfigTest {

    /** {@code application/json} extracted to satisfy the {@code MultipleStringLiterals} rule. */
    private static final String APPLICATION_JSON = "application/json";

    /** {@code application/merge-patch+json} extracted to satisfy the {@code MultipleStringLiterals} rule. */
    private static final String MERGE_PATCH_JSON = "application/merge-patch+json";

    @Test
    void shouldReturnInertDefaultWhenAnnotationAbsent() {

        final ApiMetaConfig disabled = ApiMetaConfig.disabled();

        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.summary()).isEmpty();
        assertThat(disabled.description()).isEmpty();
        assertThat(disabled.tags()).isEmpty();
        assertThat(disabled.versioning().version()).isEqualTo(1);
        assertThat(disabled.versioning().isVersioned()).isFalse();
        assertThat(disabled.idempotent()).isFalse();
        assertThat(disabled.deprecation().deprecated()).isFalse();
        assertThat(disabled.contentTypes().produces()).isEmpty();
        assertThat(disabled.contentTypes().consumes()).isEmpty();
    }

    @Test
    void shouldDefensivelyCopyTagsAndPreserveInsertionOrder() {

        final List<String> tagLiterals = List.of("alpha", "beta", "gamma");
        final Set<String> source = new LinkedHashSet<>(tagLiterals);
        final ApiMetaConfig config = new ApiMetaConfig(true, "", "", source, ApiMetaConfig.Versioning.DEFAULT,
            ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);

        source.add("delta");

        assertThat(config.tags()).containsExactlyElementsOf(tagLiterals);
        assertThatThrownBy(() -> config.tags().add("epsilon")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldDefensivelyCopyProducesAndConsumesLists() {

        final List<String> produces = new ArrayList<>(List.of(APPLICATION_JSON));
        final List<String> consumes = new ArrayList<>(List.of(APPLICATION_JSON, MERGE_PATCH_JSON));
        final ApiMetaConfig.ContentTypes contentTypes = new ApiMetaConfig.ContentTypes(produces, consumes);

        produces.add("application/xml");

        assertThat(contentTypes.produces()).containsExactly(APPLICATION_JSON);
        assertThat(contentTypes.consumes()).containsExactly(APPLICATION_JSON, MERGE_PATCH_JSON);
    }

    @Test
    void shouldRejectNullComponents() {

        assertThatThrownBy(() -> new ApiMetaConfig(true, null, "", Set.of(), ApiMetaConfig.Versioning.DEFAULT,
            ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS))
            .isInstanceOf(NullPointerException.class)
            .hasMessage("summary");
    }

    @Test
    void shouldExposeIdempotencyShortcutFromVersioning() {

        final ApiMetaConfig config = new ApiMetaConfig(true, "", "", Set.of(), new ApiMetaConfig.Versioning(2, true),
            ApiMetaConfig.Deprecation.NONE, ApiMetaConfig.ContentTypes.DEFAULTS);

        assertThat(config.idempotent()).isTrue();
        assertThat(config.versioning().version()).isEqualTo(2);
        assertThat(config.versioning().isVersioned()).isTrue();
    }
}
