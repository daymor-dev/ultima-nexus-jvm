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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.schema.BusinessKeyConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the refusals {@link TenantUniqueness} gives a cached business key it cannot serve and a column-level
 * unique no table can hold under row-level tenancy.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantUniquenessTest {

    /** The business-key field. */
    private static final String CODE = "code";

    /** The framework annotation storing a field in a secondary table. */
    private static final String IN_SECONDARY_TABLE = "dev.daymor.ultimanexus.jvm.annotation.InSecondaryTable";

    /** The type of every fixture field. */
    private static final String STRING = "java.lang.String";

    /** The {@code unique} member. */
    private static final String UNIQUE = "unique";

    /** The {@code value} member. */
    private static final String VALUE = "value";

    /** The annotation a tenant refusal names. */
    private static final String TENANT_SCOPED = "@TenantScoped";

    /** The JPA column annotation. */
    private static final String JPA_COLUMN = "jakarta.persistence.Column";

    /** The secondary table a field is stored in. */
    private static final String DETAILS = "voucher_details";

    /** The row-level tenant scope. */
    private static final TenantScope ROW_LEVEL = TenantScope.of(true, TenantStrategyKind.ROW_LEVEL);

    /** A business key whose lookups are asked to be cached. */
    private static final BusinessKeyConfig CACHED_KEY = new BusinessKeyConfig(List.of(CODE), true);

    @Test
    void shouldRefuseCachedBusinessKeyWhenRowLevelScoped() {

        // Act
        final String refusal
            = TenantUniqueness.cachedBusinessKeyRefusal(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), CACHED_KEY);

        // Assert
        assertThat(refusal).contains("@BusinessKey(cached = true)").contains(TENANT_SCOPED);
    }

    @Test
    void shouldAcceptCachedBusinessKeyWhenTenantsHaveTheirOwnSchema() {

        // Act
        final String refusal
            = TenantUniqueness.cachedBusinessKeyRefusal(TenantScope.of(true, TenantStrategyKind.SCHEMA), CACHED_KEY);

        // Assert
        assertThat(refusal).isNull();
    }

    @Test
    void shouldAcceptUncachedBusinessKeyWhenRowLevelScoped() {

        // Act
        final String refusal = TenantUniqueness.cachedBusinessKeyRefusal(
            TenantScope.of(true, TenantStrategyKind.ROW_LEVEL), new BusinessKeyConfig(List.of(CODE), false));

        // Assert
        assertThat(refusal).isNull();
    }

    @Test
    void shouldRefuseUniqueColumnInSecondaryTableWhenRowLevelScoped() {

        // Arrange
        final FakeSourceType voucher = voucherWith(FakeSourceProperty.of(CODE, STRING)
            .withAnnotation(FakeSourceAnnotation.of(JPA_COLUMN).with(UNIQUE, true))
            .withAnnotation(FakeSourceAnnotation.of(IN_SECONDARY_TABLE).with(VALUE, DETAILS)));

        // Act
        final List<String> refusals = TenantUniqueness.secondaryTableRefusals(ROW_LEVEL, voucher);

        // Assert
        assertThat(refusals).singleElement()
            .asString()
            .contains("@Column(unique = true)", "'code'", DETAILS, TENANT_SCOPED);
    }

    @Test
    void shouldRefuseUniqueColumnMappedToSecondaryTableWhenRowLevelScoped() {

        // Arrange
        final FakeSourceType voucher = voucherWith(FakeSourceProperty.of(CODE, STRING)
            .withAnnotation(FakeSourceAnnotation.of(JPA_COLUMN).with(UNIQUE, true).with("table", DETAILS)));

        // Act
        final List<String> refusals = TenantUniqueness.secondaryTableRefusals(ROW_LEVEL, voucher);

        // Assert
        assertThat(refusals).singleElement().asString().contains(DETAILS);
    }

    @Test
    void shouldAcceptUniqueColumnInSecondaryTableWhenNotRowLevelScoped() {

        // Arrange
        final FakeSourceType voucher = voucherWith(FakeSourceProperty.of(CODE, STRING)
            .withAnnotation(FakeSourceAnnotation.of(JPA_COLUMN).with(UNIQUE, true))
            .withAnnotation(FakeSourceAnnotation.of(IN_SECONDARY_TABLE).with(VALUE, DETAILS)));

        // Act / Assert
        assertThat(TenantUniqueness.secondaryTableRefusals(TenantScope.of(true, TenantStrategyKind.SCHEMA), voucher))
            .isEmpty();
        assertThat(TenantUniqueness.secondaryTableRefusals(TenantScope.NONE, voucher)).isEmpty();
    }

    @Test
    void shouldAcceptUniqueColumnInTheOwnerTableWhenRowLevelScoped() {

        // Arrange
        final FakeSourceType voucher = voucherWith(
            FakeSourceProperty.of(CODE, STRING).withAnnotation(FakeSourceAnnotation.of(JPA_COLUMN).with(UNIQUE, true)),
            FakeSourceProperty.of("label", STRING)
                .withAnnotation(FakeSourceAnnotation.of(IN_SECONDARY_TABLE).with(VALUE, DETAILS)));

        // Act / Assert
        assertThat(TenantUniqueness.secondaryTableRefusals(ROW_LEVEL, voucher)).isEmpty();
    }

    private static FakeSourceType voucherWith(final FakeSourceProperty... properties) {

        return FakeSourceType.withProperties("com.example.Voucher", SourceShape.RECORD, List.of(properties), List.of());
    }
}
