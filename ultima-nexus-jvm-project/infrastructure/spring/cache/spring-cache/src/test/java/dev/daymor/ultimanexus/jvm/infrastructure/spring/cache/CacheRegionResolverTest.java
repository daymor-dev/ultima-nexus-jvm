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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link CacheRegionResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheRegionResolverTest {

    /** Entity simple name used across cases. */
    private static final String COMPANY = "Company";

    /** Multi-word entity simple name covering snake-case derivation. */
    private static final String ORDER_LINE = "OrderLine";

    /** Explicit prefix override used by the {@code shouldHonour*} cases. */
    private static final String EXPLICIT_PREFIX = "tenant-companies";

    /** Empty configured-prefix sentinel — defers to derived prefix. */
    private static final String NO_PREFIX = "";

    /** Association field name used in collection-region cases. */
    private static final String DEPARTMENTS_FIELD = "departments";

    /** Resolver under test. */
    private final CacheRegionResolver resolver = new CacheRegionResolver();

    @Test
    void shouldDeriveByIdRegionFromEntityNameWhenPrefixBlank() {

        assertThat(resolver.byIdRegion(COMPANY, NO_PREFIX)).isEqualTo("company");
    }

    @Test
    void shouldLowerSnakeCaseMultiWordEntityName() {

        assertThat(resolver.byIdRegion(ORDER_LINE, NO_PREFIX)).isEqualTo("order_line");
    }

    @Test
    void shouldHonourExplicitPrefixOverByIdDerivation() {

        assertThat(resolver.byIdRegion(COMPANY, EXPLICIT_PREFIX)).isEqualTo(EXPLICIT_PREFIX);
    }

    @Test
    void shouldAppendDashAllSuffixForFindAllRegion() {

        assertThat(resolver.findAllRegion(COMPANY, NO_PREFIX)).isEqualTo("company-all");
    }

    @Test
    void shouldAppendDashCountSuffixForCountRegion() {

        assertThat(resolver.countRegion(COMPANY, NO_PREFIX)).isEqualTo("company-count");
    }

    @Test
    void shouldAppendDashExistsSuffixForExistsRegion() {

        assertThat(resolver.existsRegion(COMPANY, NO_PREFIX)).isEqualTo("company-exists");
    }

    @Test
    void shouldFollowHibernateConventionForNaturalIdRegion() {

        assertThat(resolver.naturalIdRegion(COMPANY, NO_PREFIX)).isEqualTo("company##NaturalId");
    }

    @Test
    void shouldFollowHibernateConventionForCollectionRegion() {

        assertThat(resolver.collectionRegion(COMPANY, NO_PREFIX, DEPARTMENTS_FIELD)).isEqualTo("company.departments");
    }

    @Test
    void shouldHonourExplicitPrefixAcrossEveryRegionShape() {

        assertThat(resolver.findAllRegion(COMPANY, EXPLICIT_PREFIX)).isEqualTo(EXPLICIT_PREFIX + "-all");
        assertThat(resolver.countRegion(COMPANY, EXPLICIT_PREFIX)).isEqualTo(EXPLICIT_PREFIX + "-count");
        assertThat(resolver.existsRegion(COMPANY, EXPLICIT_PREFIX)).isEqualTo(EXPLICIT_PREFIX + "-exists");
        assertThat(resolver.naturalIdRegion(COMPANY, EXPLICIT_PREFIX)).isEqualTo(EXPLICIT_PREFIX + "##NaturalId");
        assertThat(resolver.collectionRegion(COMPANY, EXPLICIT_PREFIX, DEPARTMENTS_FIELD))
            .isEqualTo(EXPLICIT_PREFIX + ".departments");
    }

    @Test
    void shouldRejectNullEntitySimpleName() {

        assertThatNullPointerException().isThrownBy(() -> resolver.byIdRegion(null, NO_PREFIX))
            .withMessage("entitySimpleName");
    }

    @Test
    void shouldRejectNullConfiguredPrefix() {

        assertThatNullPointerException().isThrownBy(() -> resolver.byIdRegion(COMPANY, null))
            .withMessage("configuredPrefix");
    }
}
