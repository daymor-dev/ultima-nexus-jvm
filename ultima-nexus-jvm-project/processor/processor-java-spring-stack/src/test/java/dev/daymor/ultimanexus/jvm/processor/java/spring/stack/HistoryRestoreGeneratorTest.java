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

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HistoryStrategy;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that an audited entity's generated history controllers restore a revision through the entity's own read and
 * replace, put back only what a restore may, and that the restore route is guarded by both role lists.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class HistoryRestoreGeneratorTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The entity under test. */
    private static final String ENTITY = "Payroll";

    /** The REST base path. */
    private static final String PATH = "/payrolls";

    /** The employee's name field. */
    private static final String EMPLOYEE_NAME = "employeeName";

    /** The free-text note field. */
    private static final String NOTE = "note";

    /** The restricted field. */
    private static final String SALARY = "salary";

    /** The related department's source type. */
    private static final ClassName DEPARTMENT_TYPE = ClassName.get(PACKAGE, "Department");

    /** The processor name stamped on the generated types. */
    private static final String PROCESSOR = "proc.Name";

    /** The role that may write a payroll. */
    private static final String CLERK = "CLERK";

    /** The role that may read a payroll's trail. */
    private static final String AUDITOR = "AUDITOR";

    /** The role that may read a payroll. */
    private static final String VIEWER = "VIEWER";

    /** The reactive history controller's restore interface. */
    private static final String REACTIVE_RESTORE = "implements ReactiveControllerHistoryRestore<UUID, PayrollEntity>";

    /** The restore route's security contribution. */
    private static final String RESTORE_SECURITY = "class PayrollHistoryRestoreSecurityContribution";

    @Test
    void shouldRestoreThroughTheEntityControllerWhenEntityIsReplacedOverRest() {

        // Act
        final String code
            = new HistoryControllerClassGenerator(payroll(CrudOperationSet.all()), HistoryStrategy.DIFF, PROCESSOR)
                .generate()
                .toString();

        // Assert
        assertThat(code).contains("implements MvcControllerHistoryRestore<UUID, PayrollEntity>")
            .contains("private final PayrollController entityController;")
            .contains("private final HistoryRestoreRequests historyRestoreRequests;")
            .contains("public MvcControllerFindById<UUID, ?, ?> restoreReader()")
            .contains("public MvcControllerUpdateById<UUID, ?, PayrollEntity, ?> restoreWriter()")
            .contains("return HistoryStrategy.DIFF;")
            .contains("return UUID.fromString(id);")
            .contains("return Set.of(\"employeeName\", \"note\");")
            .contains("return Set.of(\"salary\");")
            .contains("return PayrollEntity.class;");
    }

    @Test
    void shouldNeverRestoreTheOwnerWhenEntityIsOwned() {

        // Arrange
        final EntityMetadata owned = payroll(CrudOperationSet.all(), PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, EMPLOYEE_NAME, List.of(), true, "", "")));

        // Act
        final List<String> restorable = new HistoryRestoreWeave(owned, HistoryStrategy.SNAPSHOT).restorableFields();

        // Assert
        assertThat(restorable).containsExactly(NOTE);
    }

    // The reactive history controller is generated only for an entity served over reactive REST, and such an entity
    // has no servlet REST input: the restore must follow the reactive input, not the servlet one.
    @Test
    void shouldRestoreThroughTheReactiveEntityControllerWhenControllerIsReactive() {

        // Act
        final String code = new ReactiveHistoryControllerClassGenerator(
            payroll(CrudOperationSet.all(), PersistenceFlags.NONE, InputAdapterKind.REACTIVE_REST),
            HistoryStrategy.SNAPSHOT, PROCESSOR).generate().toString();

        // Assert
        assertThat(code).contains(REACTIVE_RESTORE)
            .contains("public ReactiveControllerFindById<UUID, ?, ?> restoreReader()")
            .contains("public ReactiveControllerUpdateById<UUID, PayrollEntity, ?, ?> restoreWriter()")
            .contains("return HistoryStrategy.SNAPSHOT;");
    }

    @Test
    void shouldServeTheTrailOnlyWhenEntityHasNoReplace() {

        // Act
        final String code = new HistoryControllerClassGenerator(payroll(CrudOperationSet.of("SAVE", "FIND_BY_ID")),
            HistoryStrategy.SNAPSHOT, PROCESSOR).generate().toString();

        // Assert
        assertThat(code).contains("implements MvcControllerHistory {").doesNotContain("restore");
    }

    @Test
    void shouldDemandWriteAndTrailRolesWhenRestoreRouteIsGuarded() {

        // Act
        final String code = EntitySecurityContributionGenerator
            .generateHistoryRestore(PACKAGE, ENTITY, PATH, security(), List.of(AUDITOR), PROCESSOR)
            .toString();

        // Assert
        assertThat(code).contains(RESTORE_SECURITY)
            .contains("return \"/payrolls/*/history/*/restore\";")
            .contains(
                "new SecurityContributionRules(List.of(\"AUDITOR\"), List.of(\"CLERK\"), List.of(\"CLERK\"), true)")
            .contains("public List<String> writeAlsoRequires()")
            .contains("return List.of(\"AUDITOR\");");
    }

    @Test
    void shouldAddNoSecondListWhenTrailIsOpenToAnySignedInCaller() {

        // Act
        final String code = EntitySecurityContributionGenerator
            .generateHistoryRestore(PACKAGE, ENTITY, PATH, security(), List.of(), PROCESSOR)
            .toString();

        // Assert
        assertThat(code).doesNotContain("writeAlsoRequires");
    }

    @Test
    void shouldGuardTheRestoreRouteWithTheEntityReadRolesWhenHistoryNamesNone() {

        // Arrange
        final List<JavaFile> sink = new ArrayList<>();
        final EntityMetadata metadata = payroll(CrudOperationSet.all());

        // Act
        HistoryStackEmitter.emit(sink, metadata, new HistoryConfig(true, HistoryStrategy.SNAPSHOT, true, List.of()),
            metadata.adapterPlan(), PROCESSOR);

        // Assert
        assertThat(sink).map(Object::toString)
            .anySatisfy(file -> assertThat(file).contains("PayrollHistoryRestoreSecurityContribution")
                .contains("return List.of(\"VIEWER\");"));
    }

    @Test
    void shouldGuardTheRestoreRouteWhenEntityIsServedOverReactiveRest() {

        // Arrange
        final List<JavaFile> sink = new ArrayList<>();
        final EntityMetadata metadata
            = payroll(CrudOperationSet.all(), PersistenceFlags.NONE, InputAdapterKind.REACTIVE_REST);

        // Act
        HistoryStackEmitter.emit(sink, metadata, new HistoryConfig(true, HistoryStrategy.SNAPSHOT, true, List.of()),
            metadata.adapterPlan(), PROCESSOR);

        // Assert
        assertThat(sink).map(Object::toString)
            .anySatisfy(file -> assertThat(file).contains(RESTORE_SECURITY))
            .anySatisfy(file -> assertThat(file).contains("class PayrollHistoryController").contains(REACTIVE_RESTORE));
    }

    @Test
    void shouldServeNoRestoreWhenEntityHasNoRestInput() {

        // Arrange
        final EntityMetadata metadata
            = payroll(CrudOperationSet.all(), PersistenceFlags.NONE, InputAdapterKind.MESSAGING);

        // Act
        final boolean applies = new HistoryRestoreWeave(metadata, HistoryStrategy.SNAPSHOT).applies();

        // Assert
        assertThat(applies).isFalse();
    }

    private static EntityMetadata payroll(final CrudOperationSet operations) {

        return payroll(operations, PersistenceFlags.NONE);
    }

    private static EntityMetadata payroll(final CrudOperationSet operations, final PersistenceFlags flags) {

        return payroll(operations, flags, InputAdapterKind.REST);
    }

    private static EntityMetadata payroll(
        final CrudOperationSet operations, final PersistenceFlags flags, final InputAdapterKind input) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final ClassName text = ClassName.get(String.class);
        final RelationshipDescriptor department = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE, "DepartmentEntity"),
                DEPARTMENT_TYPE),
            new RelationshipMapping(false, "", "payrolls", false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("id", uuid, List.of(), false, false, false, null),
                new PropertyDescriptor(EMPLOYEE_NAME, text, List.of(), false, false, false, null),
                new PropertyDescriptor(SALARY, ClassName.get("java.math", "BigDecimal"), List.of(), false, false, false,
                    null),
                new PropertyDescriptor("department", DEPARTMENT_TYPE, List.of(), false, false, false, department),
                new PropertyDescriptor(NOTE, text, List.of(), false, false, false, null));
        final DtoContext defaults = DtoContext.DEFAULT;
        return EntityMetadata.builder()
            .naming(PACKAGE, ENTITY, ClassName.get(PACKAGE, ENTITY), ClassName.get(PACKAGE, ENTITY + "Entity"),
                DtoTypology.SAME)
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(operations, PATH)
            .persistence("payroll", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(OutputAdapterKind.JPA)))
            .dtoContext(new DtoContext(defaults.dtoConfig(), defaults.naming(), security(), defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .build();
    }

    private static SecurityConfig security() {

        final Map<String, RestrictedFieldConfig> fields = new LinkedHashMap<>();
        fields.put(SALARY, new RestrictedFieldConfig(List.of("PAYROLL"), false, true, MaskStrategy.EXCLUDE));
        final SecurityConfig bare = SecurityConfig.bare();
        return new SecurityConfig(true, new SecurityRoleMatrix(List.of(VIEWER), List.of(CLERK), List.of()),
            bare.preAuth(), true, bare.csrfMode(), bare.cors(), fields);
    }
}
