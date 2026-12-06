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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The freshness coordinates a blocking relational adapter reads off a stored entity: its optimistic-lock version and
 * the instant it was last modified.
 *
 * <p>
 * The domain type of a versioned or auditable entity omits both, so the adapter reads them off the stored entity
 * before it maps and hands them to the application layer as a {@code VersionSnapshot}: the {@code ETag} of a
 * versioned entity is derived from the first, the {@code Last-Modified} of an auditable one from the second. The
 * stores that stamp both themselves (Spring Data JDBC, jOOQ) emit them through this one expression, so no emitter
 * decides on its own which accessor carries which coordinate.
 * </p>
 *
 * {@snippet :
 *
 * String snapshot = EntitySnapshot.expression(metadata, "entity");
 * // new $T(entity.getVersion(), entity.getLastModifiedAt())
 * }
 *
 * @author Malcolm Rozé
 * @see    SoftDeletePortSurface
 * @since  0.9.0
 */
final class EntitySnapshot {

    /** The literal standing for a coordinate the entity does not carry. */
    private static final String ABSENT = "null";

    private EntitySnapshot() {

        // Not instantiable
    }

    /**
     * Returns whether the entity carries any freshness coordinate.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the entity is versioned or auditable.
     */
    static boolean captured(final EntityMetadata metadata) {

        return metadata.versioned() || metadata.auditable();
    }

    /**
     * The constructor arguments of a {@code VersionSnapshot} read off the entity held in the named variable.
     *
     * @param  metadata  the entity metadata.
     * @param  entityVar the variable holding the stored entity.
     * @return           the version and last-modified expressions, {@code null} for a coordinate the entity lacks.
     */
    static String arguments(final EntityMetadata metadata, final String entityVar) {

        return version(metadata, entityVar) + ", " + lastModified(metadata, entityVar);
    }

    /**
     * A {@code new VersionSnapshot(...)} expression whose type placeholder the caller binds to the snapshot class.
     *
     * @param  metadata  the entity metadata.
     * @param  entityVar the variable holding the stored entity.
     * @return           the expression, with one {@code $T} for {@code VersionSnapshot}.
     */
    static String expression(final EntityMetadata metadata, final String entityVar) {

        return "new $T(" + arguments(metadata, entityVar) + ")";
    }

    /**
     * The name of the write variant that reports the freshness coordinates of what it stored.
     *
     * @param  name      the plain write's name.
     * @param  versioned whether the variant that reports the snapshot is wanted.
     * @return           the name with the {@code Versioned} suffix when it is.
     */
    static String versionedName(final String name, final boolean versioned) {

        if (versioned) {

            return name + "Versioned";
        }
        return name;
    }

    /**
     * The type a write answers: the domain model alone, or paired with the freshness coordinates.
     *
     * @param  domainType the domain type the port speaks.
     * @param  versioned  whether the write reports the snapshot.
     * @return            the return type.
     */
    static TypeName writeResult(final ClassName domainType, final boolean versioned) {

        if (versioned) {

            return ParameterizedTypeName.get(SpringClassNames.VERSIONED_RESULT, domainType);
        }
        return domainType;
    }

    /**
     * The plain write of an entity whose reporting variant is the one body: it delegates to the variant and drops the
     * snapshot, so the model returned and the coordinates reported come from the same write.
     *
     * @param  name       the plain write's name.
     * @param  domainType the domain type the port speaks.
     * @param  params     the parameters, forwarded unchanged.
     * @return            the method.
     */
    static MethodSpec plainWrite(final String name, final ClassName domainType, final List<ParameterSpec> params) {

        final String arguments = String.join(", ", params.stream().map(parameter -> parameter.name).toList());
        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(domainType)
            .addParameters(params)
            .addStatement("return $N($L).body()", versionedName(name, true), arguments)
            .build();
    }

    private static String version(final EntityMetadata metadata, final String entityVar) {

        if (metadata.versioned()) {

            return entityVar + ".getVersion()";
        }
        return ABSENT;
    }

    private static String lastModified(final EntityMetadata metadata, final String entityVar) {

        if (metadata.auditable()) {

            return entityVar + ".getLastModifiedAt()";
        }
        return ABSENT;
    }
}
