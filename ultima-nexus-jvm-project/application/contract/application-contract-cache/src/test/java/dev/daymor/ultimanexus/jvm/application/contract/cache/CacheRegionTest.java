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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CacheRegion}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheRegionTest {

    /** Single-word entity name fixture. */
    private static final String COMPANY = "Company";

    /** Multi-word entity name fixture. */
    private static final String ORDER_LINE = "OrderLine";

    /** Derived prefix matching {@link #COMPANY}. */
    private static final String COMPANY_PREFIX = "company";

    /** Sample collection-association field name. */
    private static final String DEPARTMENTS = "departments";

    /** Expected collection-cache region name for the {@link #DEPARTMENTS} field. */
    private static final String COMPANY_DEPARTMENTS_REGION = "company.departments";

    @Nested
    class PrefixDerivation {

        @Test
        void shouldLowercaseSingleWord() {

            assertThat(CacheRegion.prefixFromEntityName(COMPANY)).isEqualTo(COMPANY_PREFIX);
        }

        @Test
        void shouldInsertUnderscoreBetweenCamelCaseWords() {

            assertThat(CacheRegion.prefixFromEntityName(ORDER_LINE)).isEqualTo("order_line");
        }

        @Test
        void shouldRejectNullSimpleName() {

            assertThatThrownBy(() -> CacheRegion.prefixFromEntityName(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        void shouldRejectEmptySimpleName() {

            assertThatThrownBy(() -> CacheRegion.prefixFromEntityName("")).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    class RegionNames {

        @Test
        void shouldReturnByIdRegionAsBarePrefix() {

            assertThat(CacheRegion.byId(COMPANY_PREFIX)).isEqualTo(COMPANY_PREFIX);
        }

        @Test
        void shouldAppendCollectionSuffixForFindAllRegion() {

            assertThat(CacheRegion.findAll(COMPANY_PREFIX)).isEqualTo("company-all");
        }

        @Test
        void shouldAppendCountSuffixForCountRegion() {

            assertThat(CacheRegion.count(COMPANY_PREFIX)).isEqualTo("company-count");
        }

        @Test
        void shouldAppendExistsSuffixForExistsRegion() {

            assertThat(CacheRegion.exists(COMPANY_PREFIX)).isEqualTo("company-exists");
        }

        @Test
        void shouldAppendNaturalIdSuffixFollowingHibernateConvention() {

            assertThat(CacheRegion.naturalId(COMPANY_PREFIX)).isEqualTo("company##NaturalId");
        }

        @Test
        void shouldFormatCollectionRegionAsPrefixDotFieldFollowingHibernateConvention() {

            assertThat(CacheRegion.collection(COMPANY_PREFIX, DEPARTMENTS)).isEqualTo(COMPANY_DEPARTMENTS_REGION);
        }

        @Test
        void shouldLowercaseCollectionFieldName() {

            assertThat(CacheRegion.collection(COMPANY_PREFIX, "Departments")).isEqualTo(COMPANY_DEPARTMENTS_REGION);
        }
    }

    @Nested
    class ArgumentValidation {

        @Test
        void shouldRejectNullPrefix() {

            assertThatThrownBy(() -> CacheRegion.byId(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        void shouldRejectEmptyPrefix() {

            assertThatThrownBy(() -> CacheRegion.findAll("")).isInstanceOf(IllegalArgumentException.class);
        }

        @Test
        void shouldRejectNullFieldNameOnCollectionRegion() {

            assertThatThrownBy(() -> CacheRegion.collection(COMPANY_PREFIX, null))
                .isInstanceOf(NullPointerException.class);
        }

        @Test
        void shouldRejectEmptyFieldNameOnCollectionRegion() {

            assertThatThrownBy(() -> CacheRegion.collection(COMPANY_PREFIX, ""))
                .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
