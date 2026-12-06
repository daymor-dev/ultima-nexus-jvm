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

package dev.daymor.ultimanexus.jvm.processor.java.jdbc;

import com.squareup.javapoet.ClassName;

/**
 * Centralises the Spring Data relational-mapping {@link ClassName}
 * constants the {@link JdbcEntityClassGenerator} emits into generated
 * source.
 *
 * <p>
 * Following the framework's import rule for code generators, every
 * {@code (package, simple-name)} pair the JDBC entity generator emits
 * lives here as a named constant rather than an inline string, so the
 * generated source stays free of fully-qualified type names and the
 * dependency on Spring Data's mapping annotations is visible to tooling.
 * </p>
 *
 * <p>
 * Spring Data JDBC and Spring Data R2DBC share the same relational
 * mapping annotations, so these constants name the same types the R2DBC
 * entity generator emits. They are declared separately rather than shared
 * because the two processors are independent backends: neither module
 * depends on the other, and a future divergence in either backend's
 * mapping must not ripple into the other.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec table = AnnotationSpec.builder(JdbcClassNames.TABLE).addMember("value", "$S", "account").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcEntityClassGenerator
 * @since  0.9.0
 */
final class JdbcClassNames {

    /** The Spring Data relational mapping package. */
    private static final String MAPPING_PACKAGE = "org.springframework.data.relational.core.mapping";

    /** The Spring Data annotation package. */
    private static final String ANNOTATION_PACKAGE = "org.springframework.data.annotation";

    /** The Spring Data JDBC mapping package. */
    private static final String JDBC_MAPPING_PACKAGE = "org.springframework.data.jdbc.core.mapping";

    /** The framework's Spring Data JDBC runtime package. */
    private static final String RUNTIME_PACKAGE = "dev.daymor.ultimanexus.jvm.infrastructure.jdbc";

    /** The relational {@code @Table} class-level mapping annotation. */
    static final ClassName TABLE = ClassName.get(MAPPING_PACKAGE, "Table");

    /** The relational {@code @Column} field-level mapping annotation. */
    static final ClassName COLUMN = ClassName.get(MAPPING_PACKAGE, "Column");

    /** The Spring Data optimistic-locking {@code @Version} annotation. */
    static final ClassName VERSION = ClassName.get(ANNOTATION_PACKAGE, "Version");

    /** The {@code @InsertOnlyProperty} annotation, which keeps a column out of every update. */
    static final ClassName INSERT_ONLY_PROPERTY = ClassName.get(MAPPING_PACKAGE, "InsertOnlyProperty");

    /** The Spring Data {@code @Transient} annotation, which keeps a property out of the mapping. */
    static final ClassName TRANSIENT = ClassName.get(ANNOTATION_PACKAGE, "Transient");

    /** The Spring Data {@code @Id} primary-key annotation. */
    static final ClassName ID = ClassName.get(ANNOTATION_PACKAGE, "Id");

    /** The {@code @MappedCollection} annotation mapping an owned child collection. */
    static final ClassName MAPPED_COLLECTION = ClassName.get(MAPPING_PACKAGE, "MappedCollection");

    /** The typed id reference standing in for an association to another aggregate. */
    static final ClassName AGGREGATE_REFERENCE = ClassName.get(JDBC_MAPPING_PACKAGE, "AggregateReference");

    /** The JDBC runtime's marker of the property holding a row's tenant. */
    static final ClassName JDBC_TENANT_COLUMN = ClassName.get(RUNTIME_PACKAGE, "JdbcTenantColumn");

    private JdbcClassNames() {

        // Not instantiable
    }
}
