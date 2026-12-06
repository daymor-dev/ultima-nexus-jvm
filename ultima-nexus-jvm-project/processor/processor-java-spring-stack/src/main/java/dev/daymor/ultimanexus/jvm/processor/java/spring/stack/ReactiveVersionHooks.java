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

import java.time.Instant;
import java.util.function.Predicate;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * The members that let a reactive controller and service of a {@code versioned = true} entity read and check the
 * entity's optimistic-lock version.
 *
 * <p>
 * The reactive controllers are generic over the model, so they cannot read a version themselves; their hooks default
 * to "no version". A versioned entity overrides them here: the controller publishes the version as the {@code ETag},
 * hands the version a caller names in {@code If-Match} to the write, and answers a stale {@code PATCH} with
 * {@code 412 Precondition Failed}; the service tells the patch flow which version the loaded row holds.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveVersionHooks.addControllerHooks(builder, metadata);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveControllerClassGenerator
 * @since  0.9.0
 */
final class ReactiveVersionHooks {

    /** The model parameter name. */
    private static final String MODEL = "model";

    /** The version property name. */
    private static final String VERSION = "version";

    /** The If-Match header parameter name. */
    private static final String IF_MATCH = "ifMatch";

    /** The If-Unmodified-Since header parameter name. */
    private static final String IF_UNMODIFIED_SINCE = "ifUnmodifiedSince";

    /**
     * The precondition the patch and delete flows evaluate against the loaded row, in the order of RFC 9110 section
     * 13.2.2: {@code If-Match} decides, and {@code If-Unmodified-Since} only when {@code If-Match} is absent. An
     * entity without a coordinate reads it as {@code null} off the snapshot.
     */
    private static final String PRECONDITION_LAMBDA
        = "return snapshot -> $T.passes($N," + " snapshot.version(), $N, snapshot.lastModifiedAt())";

    /** The shared write-precondition evaluator. */
    private static final ClassName WRITE_PRECONDITIONS = SpringClassNames.WRITE_PRECONDITIONS;

    private ReactiveVersionHooks() {

        // Not instantiable
    }

    /**
     * Adds the validator hooks to the controller of a versioned or auditable entity.
     *
     * @param builder  the controller under construction.
     * @param metadata the entity.
     */
    static void addControllerHooks(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        if (!EntitySnapshot.captured(metadata)) {

            return;
        }
        final ClassName entity = metadata.entityTypeName();

        if (metadata.operations().hasFindById()) {

            addIf(builder, metadata.versioned(), versionReader("versionOf", entity));
            addIf(builder, metadata.auditable(), lastModifiedReader("lastModifiedOf", entity));
        }

        if (metadata.operations().hasUpdateById()) {

            addIf(builder, metadata.versioned(), versionReader("writtenVersionOf", entity));
            addIf(builder, metadata.auditable(), lastModifiedReader("writtenLastModifiedOf", entity));
            addIf(builder, metadata.versioned(), withExpectedVersion(entity));
        }

        // PATCH and DELETE inherit one hook from the shared conditional-write interface: one override covers both.
        if (metadata.operations().hasPatchById() || metadata.operations().hasDeleteById()) {

            builder.addMethod(writePrecondition());
        }
    }

    /**
     * Adds the snapshot hook the patch, replace and delete flows check {@code If-Match} and
     * {@code If-Unmodified-Since} against to the service of a versioned or auditable entity.
     *
     * @param builder  the service under construction.
     * @param metadata the entity.
     */
    static void addServiceHooks(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        if (!EntitySnapshot.captured(metadata)
            || !(metadata.operations().hasPatchById()
                || metadata.operations().hasUpdateById()
                || metadata.operations().hasDeleteById())) {

            return;
        }
        builder.addMethod(MethodSpec.methodBuilder("versionSnapshotOf")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(SpringClassNames.VERSION_SNAPSHOT)
            .addParameter(ParameterSpec.builder(metadata.entityTypeName(), MODEL, Modifier.FINAL).build())
            .addStatement("return " + EntitySnapshot.expression(metadata, MODEL), SpringClassNames.VERSION_SNAPSHOT)
            .build());
    }

    /**
     * Returns whether the service of this entity can load the stored row a conditional replace or delete tests the
     * caller's precondition against: only the R2DBC port set reads back, while the messaging and HTTP-client output
     * adapters have no read port and keep the interface's refusing default (a typed 501).
     *
     * @param  metadata the entity.
     * @return          {@code true} when the entity can be replaced or deleted and its store can be read.
     */
    static boolean readsStoredRow(final EntityMetadata metadata) {

        return (metadata.operations().hasUpdateById() || metadata.operations().hasDeleteById())
            && metadata.adapterPlan().hasR2dbcOutput();
    }

    private static void addIf(final TypeSpec.Builder builder, final boolean applies, final MethodSpec method) {

        if (applies) {

            builder.addMethod(method);
        }
    }

    private static MethodSpec withExpectedVersion(final ClassName entity) {

        return MethodSpec.methodBuilder("withExpectedVersion")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(entity)
            .addParameter(ParameterSpec.builder(entity, MODEL, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(long.class, VERSION, Modifier.FINAL).build())
            .addStatement("return $N.toBuilder().version($N).build()", MODEL, VERSION)
            .build();
    }

    private static MethodSpec lastModifiedReader(final String name, final ClassName entity) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Instant.class)
            .addParameter(ParameterSpec.builder(entity, MODEL, Modifier.FINAL).build())
            .addStatement("return $N.getLastModifiedAt()", MODEL)
            .build();
    }

    private static MethodSpec versionReader(final String name, final ClassName entity) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addAnnotation(ProcessorClassNames.NULLABLE)
            .addModifiers(Modifier.PUBLIC)
            .returns(Long.class)
            .addParameter(ParameterSpec.builder(entity, MODEL, Modifier.FINAL).build())
            .addStatement("return $N.getVersion()", MODEL)
            .build();
    }

    private static MethodSpec writePrecondition() {

        return MethodSpec.methodBuilder("buildPrecondition")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(ClassName.get(Predicate.class), SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(nullableString(IF_MATCH))
            .addParameter(nullableString(IF_UNMODIFIED_SINCE))
            .addStatement(PRECONDITION_LAMBDA, WRITE_PRECONDITIONS, IF_MATCH, IF_UNMODIFIED_SINCE)
            .build();
    }

    private static ParameterSpec nullableString(final String name) {

        return ParameterSpec.builder(ClassName.get(String.class), name, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build())
            .build();
    }
}
