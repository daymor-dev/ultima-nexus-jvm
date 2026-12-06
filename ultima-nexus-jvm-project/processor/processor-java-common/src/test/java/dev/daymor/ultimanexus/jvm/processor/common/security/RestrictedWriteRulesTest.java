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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RestrictedWriteRules}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedWriteRulesTest {

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.payroll";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Payroll";

    /** A non-null, write-restricted value: required on create. */
    private static final String SALARY = "salary";

    /** A nullable, write-restricted value: optional on create. */
    private static final String BONUS = "bonus";

    /** A read-restricted value that anyone may write. */
    private static final String TAX_ID = "taxId";

    /** An unrestricted value. */
    private static final String NAME = "employeeName";

    /** The payroll role. */
    private static final String PAYROLL = "PAYROLL";

    /** The finance role. */
    private static final String FINANCE = "FINANCE";

    /** The decimal type of the money fields. */
    private static final TypeName DECIMAL = ClassName.get("java.math", "BigDecimal");

    /** The text type. */
    private static final TypeName TEXT = ClassName.get(String.class);

    @Test
    void shouldListWriteRestrictedFieldsInDeclarationOrderWithTheirRequirement() {

        final List<RestrictedWriteRules.Rule> rules = RestrictedWriteRules.of(metadata(true));

        assertThat(rules).extracting(RestrictedWriteRules.Rule::field).containsExactly(SALARY, BONUS);
        assertThat(rules).extracting(RestrictedWriteRules.Rule::requiredOnCreate).containsExactly(true, false);
        assertThat(rules.get(0).roles()).containsExactly(PAYROLL);
    }

    @Test
    void shouldListNothingWhenTheSecurityRuntimeIsNotEnabled() {

        assertThat(RestrictedWriteRules.of(metadata(false))).isEmpty();
    }

    @Test
    void shouldGatherEveryRoleThatAdmitsRestrictedWrite() {

        assertThat(RestrictedWriteRules.allRoles(RestrictedWriteRules.of(metadata(true)))).containsExactly(PAYROLL,
            FINANCE);
    }

    @Test
    void shouldListFieldsReadMaskedButWritableByAnyoneWithTheirMask() {

        final List<RestrictedWriteRules.MaskedRule> masked = RestrictedWriteRules.maskedReads(metadata(true));

        assertThat(masked).extracting(RestrictedWriteRules.MaskedRule::field).containsExactly(TAX_ID);
        assertThat(masked.get(0).roles()).containsExactly(PAYROLL);
        assertThat(masked.get(0).mask()).isEqualTo(MaskStrategy.LAST_FOUR);
        assertThat(RestrictedWriteRules.maskedReads(metadata(false))).isEmpty();
    }

    private static EntityMetadata metadata(final boolean securityEnabled) {

        final List<PropertyDescriptor> properties
            = List.of(property(NAME, TEXT, List.of()), property(SALARY, DECIMAL, List.of()),
                property(BONUS, DECIMAL, List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build())),
                property(TAX_ID, TEXT, List.of()));
        final Map<String, RestrictedFieldConfig> restricted = new LinkedHashMap<>();
        restricted.put(SALARY, new RestrictedFieldConfig(List.of(PAYROLL), false, true, MaskStrategy.EXCLUDE));
        restricted.put(BONUS, new RestrictedFieldConfig(List.of(FINANCE), false, true, MaskStrategy.EXCLUDE));
        restricted.put(TAX_ID, new RestrictedFieldConfig(List.of(PAYROLL), true, false, MaskStrategy.LAST_FOUR));
        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security = new SecurityConfig(securityEnabled, bare.roleMatrix(), bare.preAuth(), true,
            bare.csrfMode(), bare.cors(), restricted);
        final DtoContext defaults = DtoContext.DEFAULT;
        final DtoContext context = new DtoContext(defaults.dtoConfig(), defaults.naming(), security,
            defaults.observedConfig(), defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig());
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "payrolls")
            .persistence("payroll", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(context)
            .build();
    }

    private static
        PropertyDescriptor property(final String name, final TypeName type, final List<AnnotationSpec> annotations) {

        return new PropertyDescriptor(name, type, annotations, false, false, false, null);
    }
}
