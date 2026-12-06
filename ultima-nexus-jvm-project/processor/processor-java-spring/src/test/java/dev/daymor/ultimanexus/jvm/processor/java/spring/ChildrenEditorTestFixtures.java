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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Fixtures of the ordered-children editor generators: a child {@code Company} of a parent {@code Department} that
 * declared an editor on its {@code companies}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChildrenEditorTestFixtures {

    /** The ordering property of the fixtures. */
    static final String POSITION = "position";

    /** The role writing the fixtures. */
    static final String TASK_WRITER = "TASK_WRITER";

    /** The role reading the fixtures. */
    static final String USER_ROLE = "USER";

    /** The package the fixture types live in. */
    static final String PACKAGE = "com.example";

    /** The parent's collection. */
    static final String COMPANIES = "companies";

    /** The child's field naming its parent. */
    static final String DEPARTMENT_FIELD = "department";

    /** The parent record, which the child's fixture metadata calls {@code Department}. */
    static final ClassName DEPARTMENT = ClassName.get(PACKAGE, "Department");

    /** The parent's persistence entity. */
    static final ClassName DEPARTMENT_ENTITY = ClassName.get(PACKAGE, "DepartmentEntity");

    /** The type the child's model holds its parent as. */
    static final ClassName DEPARTMENT_MODEL = ClassName.get(PACKAGE, "DepartmentModel");

    /** What the parent declared on its collection of {@code Company} rows. */
    static final ChildrenEditing EDITING
        = new ChildrenEditing(COMPANIES, DEPARTMENT, DEPARTMENT_MODEL, ClassName.get("java.util", "UUID"));

    private ChildrenEditorTestFixtures() {

        // Not instantiable
    }

    static SecurityConfig secured(
        final List<String> readRoles, final List<String> writeRoles, final SecurityPreAuthConfig preAuth) {

        return new SecurityConfig(true, new SecurityRoleMatrix(readRoles, writeRoles, List.of()), preAuth, false,
            CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
    }

    static RelationshipDescriptor relationship(final @Nullable ChildrenEditing editing) {

        return new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, DEPARTMENT_ENTITY, DEPARTMENT, null,
                DEPARTMENT_MODEL, new InverseReads(COMPANIES, true, false, null, POSITION, editing)),
            new RelationshipMapping(false, "", DEPARTMENT_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
    }

    static EntityMetadata child(final RelationshipDescriptor toParent, final SecurityConfig security) {

        final PropertyDescriptor department
            = new PropertyDescriptor(DEPARTMENT_FIELD, DEPARTMENT, List.of(), false, false, false, toParent);
        final PropertyDescriptor position
            = new PropertyDescriptor(POSITION, TypeName.INT, List.of(), false, false, false, null);
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        final ClassName domain = ClassName.get(PACKAGE, GeneratorTestHelper.ENTITY_NAME);

        return EntityMetadata.builder()
            .naming(PACKAGE, GeneratorTestHelper.ENTITY_NAME, domain,
                ClassName.get(PACKAGE, GeneratorTestHelper.ENTITY_CLASS_NAME))
            .idTypeInfo(GeneratorTestHelper.UUID_TYPE, GeneratorTestHelper.UUID_TYPE)
            .api(CrudOperationSet.all(), GeneratorTestHelper.REST_PATH)
            .persistence(GeneratorTestHelper.TABLE_NAME, SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
            .dtoContext(context)
            .propertyCatalog(List.of(department, position), List.of())
            .build();
    }
}
