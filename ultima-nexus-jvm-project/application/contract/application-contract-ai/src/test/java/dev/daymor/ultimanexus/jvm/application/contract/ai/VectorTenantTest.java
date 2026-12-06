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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the tenant of a vector document and of a metadata filter: a document or a filter without one is
 * shared, and a blank tenant is refused rather than taken for the shared documents.
 *
 * @author Malcolm Rozé
 */
class VectorTenantTest {

    /** A tenant. */
    private static final String ACME = "acme";

    /** A document text. */
    private static final String TEXT = "text";

    @Test
    void shouldBeSharedWhenBuiltWithoutTenant() {

        assertThat(VectorDocument.of("d", TEXT).tenant()).isNull();
        assertThat(new VectorDocument("d", TEXT, Map.of()).tenant()).isNull();
        assertThat(MetadataFilter.none().tenant()).isNull();
        assertThat(MetadataFilter.of(MetadataFilter.Condition.exists("k")).tenant()).isNull();
    }

    @Test
    void shouldConfineTheFilterAndKeepItsConditionsWhenGivenTenant() {

        final MetadataFilter owned = MetadataFilter.of(MetadataFilter.Condition.equalTo("owner", "alice"));

        final MetadataFilter confined = owned.withTenant(ACME);

        assertThat(confined.tenant()).isEqualTo(ACME);
        assertThat(confined.conditions()).isEqualTo(owned.conditions());
        assertThat(confined.withTenant(null)).isEqualTo(owned);
        assertThat(new VectorDocument("d", TEXT, Map.of(), ACME).tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldRefuseBlankTenantWhenBuildingDocumentOrFilter() {

        assertThatThrownBy(() -> new VectorDocument("d", TEXT, Map.of(), " "))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MetadataFilter.none().withTenant("")).isInstanceOf(IllegalArgumentException.class);
    }
}
