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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the generated command-line suite of an entity with a
 * write-restricted field runs as a principal holding that field's role and
 * saves the whole row, while an entity restricting nothing keeps its body and
 * configures no principal.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CommandPrincipalSuiteTest {

    /** The payroll table, which the command line is also named after. */
    private static final String TABLE = "payroll";

    /** The probe's package. */
    private static final String PACKAGE = "com.example";

    /** The probe's simple name. */
    private static final String SIMPLE_NAME = "Payroll";

    /** The write-restricted, required field. */
    private static final String SALARY = "salary";

    /** The role admitted to write the salary. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The {@code @SpringBootTest} member carrying inline properties. */
    private static final String PROPERTIES = "properties";

    /** The owner property of the owned entity. */
    private static final String OWNER_FIELD = "employeeName";

    @Test
    void shouldGrantThePrincipalEveryRestrictedRoleWhenTheEntityRestrictsWrite() {

        assertThat(CommandPrincipalSuite.principalProperties(metadata(true), CommandPrincipalSuite.CLI_NAME_PROPERTY,
            CommandPrincipalSuite.CLI_ROLES_PROPERTY)).containsExactly("ultima-nexus.cli.principal.roles=PAYROLL");
        assertThat(CommandPrincipalSuite.saveBody(metadata(true))).contains("\"" + SALARY + "\":");
    }

    // The test generator resolves an entity without its security configuration, so the restriction
    // must also be read from the property's @RestrictedField, or the principal gets its role while the
    // body still leaves the required field out -- which no create can survive.
    @Test
    void shouldSendTheFullBodyWhenOnlyTheAnnotationDeclaresTheRestriction() {

        final EntityMetadata annotatedOnly = metadata(true, DtoContext.DEFAULT);

        assertThat(CommandPrincipalSuite.principalProperties(annotatedOnly,
            CommandPrincipalSuite.MESSAGING_NAME_PROPERTY, CommandPrincipalSuite.MESSAGING_ROLES_PROPERTY))
            .containsExactly("ultima-nexus.messaging.consumer.principal.roles=PAYROLL");
        assertThat(CommandPrincipalSuite.saveBody(annotatedOnly)).contains("\"" + SALARY + "\":");
    }

    @Test
    void shouldConfigureNoPrincipalAndKeepTheUnprivilegedBodyWhenTheEntityRestrictsNothing() {

        assertThat(CommandPrincipalSuite.principalProperties(metadata(false),
            CommandPrincipalSuite.MESSAGING_NAME_PROPERTY, CommandPrincipalSuite.MESSAGING_ROLES_PROPERTY)).isEmpty();
        assertThat(CommandPrincipalSuite.saveBody(metadata(false)))
            .isEqualTo(FtRequestBodyEmitter.unprivilegedBodyObject(metadata(false)));
    }

    // An owned entity written over a surface with no signed-in user is written by the principal the
    // surface is configured with, so the suite names that principal the subject its rows belong to.
    @Test
    void shouldNameThePrincipalTheOwnerSubjectWhenTheEntityIsOwned() {

        final EntityMetadata owned
            = metadata(false, DtoContext.DEFAULT, new OwnershipConfig(true, OWNER_FIELD, List.of(), true, "", ""));

        assertThat(CommandPrincipalSuite.principalProperties(owned, CommandPrincipalSuite.CLI_NAME_PROPERTY,
            CommandPrincipalSuite.CLI_ROLES_PROPERTY))
            .containsExactly("ultima-nexus.cli.principal.name=" + OwnershipTestPlan.OWNER_SUBJECT);
        assertThat(CommandPrincipalSuite.principalProperties(owned, CommandPrincipalSuite.MESSAGING_NAME_PROPERTY,
            CommandPrincipalSuite.MESSAGING_ROLES_PROPERTY))
            .containsExactly("ultima-nexus.messaging.consumer.principal.name=" + OwnershipTestPlan.OWNER_SUBJECT);
        assertThat(CommandPrincipalSuite.saveBody(owned))
            .contains("\"" + OWNER_FIELD + "\":\"" + OwnershipTestPlan.OWNER_SUBJECT + "\"");
    }

    @Test
    void shouldRunTheCommandLineSuiteAsThePayrollPrincipalWithTheFullBody() {

        final JavaFile file = EntityCliFunctionalTestEmitter.emit(metadata(true), "test.Processor",
            GenerateTestsConfig.TestProfileConfig.defaults());

        assertThat(file).isNotNull();
        final TypeSpec suite = file.typeSpec;
        final AnnotationSpec springBootTest = suite.annotations.stream()
            .filter(annotation -> annotation.type.equals(SpringTestClassNames.SPRING_BOOT_TEST))
            .findFirst()
            .orElseThrow();
        assertThat(springBootTest.members.get(PROPERTIES)).extracting(Object::toString)
            .containsExactly("\"spring.main.web-application-type=servlet\"",
                "\"ultima-nexus.cli.principal.roles=PAYROLL\"");
        assertThat(saveBodyOf(suite)).contains(SALARY);
    }

    private static String saveBodyOf(final TypeSpec suite) {

        return suite.methodSpecs.stream()
            .filter(method -> "getSaveBody".equals(method.name))
            .findFirst()
            .map(MethodSpec::toString)
            .orElseThrow();
    }

    private static EntityMetadata metadata(final boolean restricted) {

        return metadata(restricted, context(restricted));
    }

    private static EntityMetadata metadata(final boolean restricted, final DtoContext dtoContext) {

        return metadata(restricted, dtoContext, OwnershipConfig.none());
    }

    private static EntityMetadata metadata(
        final boolean restricted, final DtoContext dtoContext, final OwnershipConfig ownership) {

        final AnnotationSpec writeGated
            = AnnotationSpec.builder(ClassName.get("dev.daymor.ultimanexus.jvm.annotation", "RestrictedField"))
                .addMember("roles", "$S", PAYROLL_ROLE)
                .build();
        final List<AnnotationSpec> salaryAnnotations = new ArrayList<>();

        if (restricted) {

            salaryAnnotations.add(writeGated);
        }
        final List<PropertyDescriptor> properties = List.of(
            new PropertyDescriptor(SALARY, TypeName.get(BigDecimal.class), salaryAnnotations, false, false, false,
                null),
            new PropertyDescriptor(OWNER_FIELD, ClassName.get(String.class), List.of(), false, false, false, null));
        final TypeName idType = TypeName.get(UUID.class);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective(TABLE, EnumSet.noneOf(CrudOperation.class)));

        return EntityMetadata.builder()
            .naming(PACKAGE, SIMPLE_NAME, ClassName.get(PACKAGE, SIMPLE_NAME),
                ClassName.get(PACKAGE, SIMPLE_NAME + "Entity"))
            .idTypeInfo(idType, idType)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/payrolls")
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.withOwnership(false, false, false, ownership),
                InheritanceInfo.NONE, PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .dtoContext(dtoContext)
            .build();
    }

    private static DtoContext context(final boolean restricted) {

        final Map<String, RestrictedFieldConfig> fields = new LinkedHashMap<>();

        if (restricted) {

            fields.put(SALARY, new RestrictedFieldConfig(List.of(PAYROLL_ROLE), false, true, MaskStrategy.EXCLUDE));
        }
        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, bare.roleMatrix(), bare.preAuth(), true, bare.csrfMode(), bare.cors(), fields);
        final DtoContext defaults = DtoContext.DEFAULT;
        return new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
            defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig());
    }
}
