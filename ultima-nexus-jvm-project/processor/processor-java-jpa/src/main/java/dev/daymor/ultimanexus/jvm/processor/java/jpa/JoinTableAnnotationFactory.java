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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Builds the {@code @JoinTable} a many-to-many's owning side declares.
 *
 * <p>
 * The table and both of its columns are named explicitly rather than left
 * to the persistence provider's defaults, because the same table is also
 * described by the generated join entity and by the migration. Three
 * independent naming conventions for one table is one too many — naming
 * it here makes the mapping, the schema and the join entity agree by
 * construction.
 * </p>
 *
 * {@snippet :
 *
 * AnnotationSpec joinTable = JoinTableAnnotationFactory.build(relationship, "Waypoint");
 * }
 *
 * @author Malcolm Rozé
 * @see    RelationshipFieldBuilder
 * @since  0.9.0
 */
final class JoinTableAnnotationFactory {

    /** {@code jakarta.persistence}. */
    private static final String JPA = "jakarta.persistence";

    /** {@code @JoinTable}. */
    private static final ClassName JOIN_TABLE = ClassName.get(JPA, "JoinTable");

    /** {@code @JoinColumn}. */
    private static final ClassName JOIN_COLUMN = ClassName.get(JPA, "JoinColumn");

    /** The annotation member naming a table or column. */
    private static final String NAME_MEMBER = "name";

    private JoinTableAnnotationFactory() {

        // Not instantiable
    }

    /**
     * Builds the {@code @JoinTable} for the owning side, or returns
     * {@code null} when the relationship declares none — an inverse side,
     * or an owner whose table cannot be named.
     *
     * @param  relationship    the many-to-many relationship.
     * @param  ownerSimpleName the owning entity's source simple name.
     * @return                 the annotation, or {@code null}.
     */
    static @Nullable AnnotationSpec build(final RelationshipDescriptor relationship, final String ownerSimpleName) {

        if (!relationship.mappedBy().isEmpty() || ownerSimpleName.isEmpty()) {

            return null;
        }
        final String targetSimpleName = relationship.targetSourceType().simpleName();

        // The columns are named too: left to the provider's defaults they would not match the
        // migration's, which reads the same shared names — one table, one column vocabulary.
        return AnnotationSpec.builder(JOIN_TABLE)
            .addMember(NAME_MEMBER, "$S", NamingConventions.joinTableName(ownerSimpleName, targetSimpleName))
            .addMember("joinColumns", "$L", joinColumn(NamingConventions.joinColumnName(ownerSimpleName)))
            .addMember("inverseJoinColumns", "$L", joinColumn(NamingConventions.joinColumnName(targetSimpleName)))
            .build();
    }

    private static AnnotationSpec joinColumn(final String columnName) {

        return AnnotationSpec.builder(JOIN_COLUMN).addMember(NAME_MEMBER, "$S", columnName).build();
    }
}
