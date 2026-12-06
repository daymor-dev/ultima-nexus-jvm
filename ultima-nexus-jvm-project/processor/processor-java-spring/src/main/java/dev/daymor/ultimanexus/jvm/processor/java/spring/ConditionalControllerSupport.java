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

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Code-generation helper that emits the RFC 7232 conditional-request
 * hooks ({@code buildPrecondition} on write surfaces,
 * {@code buildFreshnessPredicate} + {@code buildNotModifiedResponse}
 * on the read surface) consumed by the framework MVC controller
 * defaults.
 *
 * <p>
 * The helper inspects {@link EntityMetadata#versioned()} and
 * {@link EntityMetadata#auditable()}: when both are off, no override
 * is emitted (the controller's default always-{@code true} predicate
 * stays in effect). Otherwise the override binds the inbound header
 * names to the appropriate
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.ConditionalRequestSupport}
 * call.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ConditionalControllerSupport {

    /** Source-literal for an emitted {@code null} value when a flag is off. */
    private static final String NULL_LITERAL = "null";

    /** Method name shared by PATCH / PUT / DELETE controllers. */
    private static final String BUILD_PRECONDITION = "buildPrecondition";

    /** Method name on the restore controller, which takes the same headers as the write controllers. */
    private static final String BUILD_RESTORE_PRECONDITION = "buildRestorePrecondition";

    /** Method name on the read controller that gates 304 short-circuit. */
    private static final String BUILD_FRESHNESS_PREDICATE = "buildFreshnessPredicate";

    /** Method name on the read controller that constructs the 304 response body. */
    private static final String BUILD_NOT_MODIFIED_RESPONSE = "buildNotModifiedResponse";

    /** Inbound write-side If-Match header parameter name. */
    private static final String IF_MATCH_PARAM = "ifMatch";

    /** Inbound write-side If-Unmodified-Since header parameter name. */
    private static final String IF_UNMODIFIED_SINCE_PARAM = "ifUnmodifiedSince";

    /** Inbound read-side If-None-Match header parameter name. */
    private static final String IF_NONE_MATCH_PARAM = "ifNoneMatch";

    /** Inbound read-side If-Modified-Since header parameter name. */
    private static final String IF_MODIFIED_SINCE_PARAM = "ifModifiedSince";

    /** Loaded-snapshot parameter name on the conditional builders. */
    private static final String LOADED_PARAM = "loaded";

    /** Source-snippet that reads the optimistic-lock version off the loaded snapshot. */
    private static final String LOADED_VERSION = LOADED_PARAM + ".version()";

    /** Source-snippet that reads the auditing timestamp off the loaded snapshot. */
    private static final String LOADED_LAST_MODIFIED = LOADED_PARAM + ".lastModifiedAt()";

    /** Statement prefix shared by the two predicate-emitting builders. */
    private static final String RETURN_LAMBDA = "return " + LOADED_PARAM + " -> ";

    private ConditionalControllerSupport() {

        // Not instantiable
    }

    private static String versionExprFor(final EntityMetadata metadata) {

        if (metadata.versioned()) {

            return LOADED_VERSION;
        }

        return NULL_LITERAL;
    }

    private static String lastModifiedExprFor(final EntityMetadata metadata) {

        if (metadata.auditable()) {

            return LOADED_LAST_MODIFIED;
        }

        return NULL_LITERAL;
    }

    /**
     * Returns {@code true} when the entity has at least one validator
     * (a JPA {@code @Version} field or a Spring Data
     * {@code @LastModifiedDate} field) — meaning conditional-request
     * overrides should be emitted on its generated controller.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when an override is warranted.
     */
    static boolean hasValidators(final EntityMetadata metadata) {

        return metadata.versioned() || metadata.auditable();
    }

    /**
     * Adds the {@code buildPrecondition} override to a write
     * controller (PATCH / PUT / DELETE). Caller-checked: only invoke
     * when {@link #hasValidators(EntityMetadata)} returns {@code true}.
     *
     * @param builder  the controller class builder.
     * @param metadata the entity metadata.
     */
    static void addWritePreconditionOverride(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        builder.addMethod(buildWritePreconditionOverride(metadata));
    }

    /**
     * Adds the {@code buildFreshnessPredicate} +
     * {@code buildNotModifiedResponse} overrides to the
     * {@code findById} read controller. Caller-checked: only invoke
     * when {@link #hasValidators(EntityMetadata)} returns {@code true}.
     *
     * @param builder  the controller class builder.
     * @param metadata the entity metadata.
     */
    static void addReadConditionalOverrides(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        builder.addMethod(buildFreshnessPredicateOverride(metadata));
        builder.addMethod(buildNotModifiedResponseOverride(metadata));
    }

    /**
     * Adds the {@code buildRestorePrecondition} override to the controller of a restorable entity, so a restore
     * evaluates {@code If-Match} / {@code If-Unmodified-Since} exactly as a delete does. Caller-checked: only invoke
     * when {@link #hasValidators(EntityMetadata)} returns {@code true}.
     *
     * @param builder  the controller class builder.
     * @param metadata the entity metadata.
     */
    static void addRestorePreconditionOverride(final TypeSpec.Builder builder, final EntityMetadata metadata) {

        builder.addMethod(buildWritePreconditionOverride(metadata, BUILD_RESTORE_PRECONDITION));
    }

    private static MethodSpec buildWritePreconditionOverride(final EntityMetadata metadata) {

        return buildWritePreconditionOverride(metadata, BUILD_PRECONDITION);
    }

    private static MethodSpec buildWritePreconditionOverride(final EntityMetadata metadata, final String name) {

        final ParameterizedTypeName predicateOfEntity
            = ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT);

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(predicateOfEntity)
            .addParameter(nullableStringParam(IF_MATCH_PARAM))
            .addParameter(nullableStringParam(IF_UNMODIFIED_SINCE_PARAM))
            .addStatement(RETURN_LAMBDA
                + "$T.passes("
                + IF_MATCH_PARAM
                + ", "
                + versionExprFor(metadata)
                + ", "
                + IF_UNMODIFIED_SINCE_PARAM
                + ", "
                + lastModifiedExprFor(metadata)
                + ")", SpringClassNames.WRITE_PRECONDITIONS)
            .build();
    }

    private static MethodSpec buildFreshnessPredicateOverride(final EntityMetadata metadata) {

        final ParameterizedTypeName predicateOfEntity
            = ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT);

        return MethodSpec.methodBuilder(BUILD_FRESHNESS_PREDICATE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(predicateOfEntity)
            .addParameter(nullableStringParam(IF_NONE_MATCH_PARAM))
            .addParameter(nullableStringParam(IF_MODIFIED_SINCE_PARAM))
            .addStatement(RETURN_LAMBDA
                + "$T.ifNoneMatchPasses("
                + IF_NONE_MATCH_PARAM
                + ", "
                + versionExprFor(metadata)
                + ") && $T.ifModifiedSincePasses("
                + IF_MODIFIED_SINCE_PARAM
                + ", "
                + lastModifiedExprFor(metadata)
                + ")", SpringClassNames.CONDITIONAL_REQUEST_SUPPORT, SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build();
    }

    private static MethodSpec buildNotModifiedResponseOverride(final EntityMetadata metadata) {

        final ParameterizedTypeName responseEntityOfVoid
            = ParameterizedTypeName.get(SpringClassNames.RESPONSE_ENTITY, ClassName.get(Void.class));

        return MethodSpec.methodBuilder(BUILD_NOT_MODIFIED_RESPONSE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityOfVoid)
            .addParameter(ParameterSpec.builder(SpringClassNames.VERSION_SNAPSHOT, LOADED_PARAM)
                .addModifiers(Modifier.FINAL)
                .build())
            .addStatement(
                "return $T.notModified(" + versionExprFor(metadata) + ", " + lastModifiedExprFor(metadata) + ")",
                SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build();
    }

    private static ParameterSpec nullableStringParam(final String name) {

        return ParameterSpec.builder(ClassName.get(String.class), name)
            .addAnnotation(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build())
            .addModifiers(Modifier.FINAL)
            .build();
    }
}
