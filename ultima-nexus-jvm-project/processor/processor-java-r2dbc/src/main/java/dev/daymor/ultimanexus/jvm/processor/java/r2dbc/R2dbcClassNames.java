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

package dev.daymor.ultimanexus.jvm.processor.java.r2dbc;

import com.squareup.javapoet.ClassName;

/**
 * Centralises the Spring Data R2DBC relational-mapping {@link ClassName}
 * constants the {@link R2dbcEntityClassGenerator} emits into generated
 * source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the R2DBC entity generator emits
 * lives here as a named constant rather than an inline string, so the
 * generated source stays free of fully-qualified type names and the
 * dependency on Spring Data R2DBC's mapping annotations is visible to
 * tooling.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec table = AnnotationSpec.builder(R2dbcClassNames.TABLE).addMember("value", "$S", "account").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcEntityClassGenerator
 * @since  0.9.0
 */
final class R2dbcClassNames {

    /** The Spring Data relational mapping package. */
    private static final String MAPPING_PACKAGE = "org.springframework.data.relational.core.mapping";

    /** The Spring Data annotation package. */
    private static final String ANNOTATION_PACKAGE = "org.springframework.data.annotation";

    /** The runtime package of the R2DBC persistence helpers. */
    private static final String RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.r2dbc";

    /** The runtime's marker of the property holding a row's tenant. */
    static final ClassName R2DBC_TENANT_COLUMN = ClassName.get(RUNTIME_PACKAGE, "R2dbcTenantColumn");

    /** The R2DBC {@code @Table} class-level mapping annotation. */
    static final ClassName TABLE = ClassName.get(MAPPING_PACKAGE, "Table");

    /** The R2DBC {@code @Column} field-level mapping annotation. */
    static final ClassName COLUMN = ClassName.get(MAPPING_PACKAGE, "Column");

    /** The Spring Data optimistic-locking {@code @Version} annotation. */
    static final ClassName VERSION = ClassName.get(ANNOTATION_PACKAGE, "Version");

    /** The {@code @InsertOnlyProperty} annotation, which keeps a column out of every update. */
    static final ClassName INSERT_ONLY_PROPERTY = ClassName.get(MAPPING_PACKAGE, "InsertOnlyProperty");

    /** The Spring Data {@code @Id} primary-key annotation. */
    static final ClassName ID = ClassName.get(ANNOTATION_PACKAGE, "Id");

    /** The Spring Data {@code @Transient} mapping-exclusion annotation. */
    static final ClassName TRANSIENT = ClassName.get(ANNOTATION_PACKAGE, "Transient");

    /** The Spring Data {@code @PersistenceCreator} constructor-selection annotation. */
    static final ClassName PERSISTENCE_CREATOR = ClassName.get(ANNOTATION_PACKAGE, "PersistenceCreator");

    private R2dbcClassNames() {

        // Not instantiable
    }
}
