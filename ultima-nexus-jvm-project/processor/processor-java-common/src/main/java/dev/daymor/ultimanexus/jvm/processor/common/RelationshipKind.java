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

package dev.daymor.ultimanexus.jvm.processor.common;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Identifies the type and target of a JPA relationship.
 *
 * <p>
 * Combines the JPA cardinality ({@link RelationshipDescriptor.Type})
 * with both the generated entity class name and the original
 * user-facing source type name of the related entity.
 * </p>
 *
 * {@snippet :
 *
 * RelationshipKind kind = new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE,
 *     ClassName.get("com.example", "CompanyEntity"), ClassName.get("com.example", "Company"));
 * }
 *
 * @param  type                   the JPA relationship type
 * @param  targetEntityType       the generated entity class name of
 *                                the related type
 * @param  targetSourceType       the source type of the related entity
 *                                (user's record / interface)
 * @param  targetEntityMapperType the related type's generated
 *                                Domain-to-Entity mapper, or {@code null}
 *                                when it generates none because its entity
 *                                is its domain model
 * @param  targetDomainType       the related type's domain model — its
 *                                generated model, or the source type itself
 *                                when that already is one — or {@code null}
 *                                when its entity is its domain model
 * @param  inverseReads           the reads the related type declared on its
 *                                side of this relationship
 * @param  targetRestPath         the REST collection path the related type's
 *                                endpoints are mapped under — the path it
 *                                declares, or the one derived from its name
 * @author                        Malcolm Rozé
 * @since                         0.9.0
 */
public record RelationshipKind(
    RelationshipDescriptor.Type type, ClassName targetEntityType, ClassName targetSourceType,
    @Nullable ClassName targetEntityMapperType, @Nullable ClassName targetDomainType, InverseReads inverseReads,
    String targetRestPath) {

    /**
     * Creates a kind for a related type that declares no REST path of its own,
     * so its endpoints sit under the path derived from its name.
     *
     * @param type                   the relationship cardinality.
     * @param targetEntityType       the generated entity class name.
     * @param targetSourceType       the related source class name.
     * @param targetEntityMapperType the related type's mapper, or
     *                               {@code null}.
     * @param targetDomainType       the related type's domain model, or
     *                               {@code null}.
     * @param inverseReads           the inverse side's declared reads.
     */
    public RelationshipKind(
        final RelationshipDescriptor.Type type, final ClassName targetEntityType, final ClassName targetSourceType,
        @Nullable final ClassName targetEntityMapperType, @Nullable final ClassName targetDomainType,
        final InverseReads inverseReads) {

        this(type, targetEntityType, targetSourceType, targetEntityMapperType, targetDomainType, inverseReads,
            NamingConventions.toRestPath(targetSourceType.simpleName()));
    }

    /**
     * Creates a kind whose related type's domain model and inverse reads are
     * not known.
     *
     * @param type                   the relationship cardinality.
     * @param targetEntityType       the generated entity class name.
     * @param targetSourceType       the related source class name.
     * @param targetEntityMapperType the related type's mapper, or
     *                               {@code null}.
     */
    public RelationshipKind(
        final RelationshipDescriptor.Type type, final ClassName targetEntityType, final ClassName targetSourceType,
        @Nullable final ClassName targetEntityMapperType) {

        this(type, targetEntityType, targetSourceType, targetEntityMapperType, null, InverseReads.NONE);
    }

    /**
     * Creates a kind for a related type that generates no mapper.
     *
     * @param type             the relationship cardinality.
     * @param targetEntityType the generated entity class name.
     * @param targetSourceType the related source class name.
     */
    public RelationshipKind(
        final RelationshipDescriptor.Type type, final ClassName targetEntityType, final ClassName targetSourceType) {

        this(type, targetEntityType, targetSourceType, null);
    }

    /**
     * Returns this kind with a different cardinality, every fact about the
     * related type kept.
     *
     * @param  resolved the cardinality the declaration settled on.
     * @return          the re-typed kind.
     */
    public RelationshipKind withType(final RelationshipDescriptor.Type resolved) {

        return new RelationshipKind(resolved, targetEntityType, targetSourceType, targetEntityMapperType,
            targetDomainType, inverseReads, targetRestPath);
    }

    /**
     * Returns this kind carrying the reads the related type declared on its
     * side.
     *
     * @param  reads the inverse side's declared reads.
     * @return       the kind carrying them.
     */
    public RelationshipKind withInverseReads(final InverseReads reads) {

        return new RelationshipKind(type, targetEntityType, targetSourceType, targetEntityMapperType, targetDomainType,
            reads, targetRestPath);
    }

    /**
     * Returns this kind with the REST collection path the related type's
     * endpoints are mapped under.
     *
     * {@snippet :
     *
     * RelationshipKind kind = detected.withTargetRestPath("/catalogue");
     * }
     *
     * @param  path the related type's resolved REST path.
     * @return      the kind carrying it.
     */
    public RelationshipKind withTargetRestPath(final String path) {

        return new RelationshipKind(type, targetEntityType, targetSourceType, targetEntityMapperType, targetDomainType,
            inverseReads, path);
    }
}
