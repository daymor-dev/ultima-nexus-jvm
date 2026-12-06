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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the refusal of a unique that no table can hold, on every front end that runs the declaration checks.
 *
 * <p>
 * Under row-level {@code @TenantScoped} every unique leads with the tenant column, which only the owner table has, so a
 * unique on a field stored in a secondary table would make the generated migration and mapping name a column the
 * table does not have. The declaration is refused at compile time instead.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecondaryTableUniqueCheckTest {

    /** The entity's package. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity. */
    private static final String VOUCHER = "Voucher";

    /** The secondary table. */
    private static final String DETAILS = "voucher_details";

    /** The field stored in the secondary table. */
    private static final String CODE = "code";

    @ParameterizedTest
    @EnumSource(StackFrontEnd.class)
    void shouldRefuseUniqueOnSecondaryTableFieldWhenRowLevelScoped(final StackFrontEnd frontEnd) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final EntityMetadata metadata = metadata(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL));

        // Act
        final boolean passed
            = EntityChecks.passed(CheckFixtures.checked(frontEnd, CheckFixtures.voucher(), metadata), environment);

        // Assert
        assertThat(passed).isFalse();
        assertThat(environment.recorded().errors())
            .anySatisfy(error -> assertThat(error).contains("(tenantId, code)", DETAILS, "@InSecondaryTable"));
    }

    @ParameterizedTest
    @EnumSource(StackFrontEnd.class)
    void shouldAcceptUniqueOnSecondaryTableFieldWhenNotTenantScoped(final StackFrontEnd frontEnd) {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean passed = EntityChecks
            .passed(CheckFixtures.checked(frontEnd, CheckFixtures.voucher(), metadata(TenantScope.NONE)), environment);

        // Assert
        assertThat(environment.recorded().errors()).noneSatisfy(error -> assertThat(error).contains(DETAILS));
        assertThat(passed).isTrue();
    }

    private static EntityMetadata metadata(final TenantScope scope) {

        final TypeName uuid = ClassName.get("java.util", "UUID");
        final AnnotationSpec routing = AnnotationSpec.builder(ProcessorClassNames.FRAMEWORK_IN_SECONDARY_TABLE)
            .addMember("value", "$S", DETAILS)
            .build();
        final PersistenceConfig config = new PersistenceConfig(false, false, false, List.of(),
            List.of(new PersistenceConfig.SecondaryTableDefinition(DETAILS, "voucher_id")), false)
            .withUniqueConstraints(List.of(new PersistenceConfig.UniqueConstraintDefinition("", List.of(CODE))));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, VOUCHER, ClassName.get(PACKAGE_NAME, VOUCHER),
                ClassName.get(PACKAGE_NAME, "VoucherEntity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(new PropertyDescriptor(CODE, ClassName.get("java.lang", "String"),
                List.of(routing), false, false, false, null)), List.of())
            .api(CrudOperationSet.all(), "/vouchers")
            .persistence("voucher", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, scope, OwnershipConfig.none()),
                new InheritanceInfo("NONE", "dtype", ""), config)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
