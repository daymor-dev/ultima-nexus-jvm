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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;

/**
 * Code-generation helper that emits the conditional-request reply
 * overrides on a generated {@code {Entity}InputAdapter} when the
 * entity's DTO topology maps the response body to a type that omits
 * the persistence-side {@code @Version} / last-modified columns
 * (SINGLE / SPLIT mode) and the entity carries at least one RFC 7232
 * validator (versioned or auditable).
 *
 * <p>
 * In that configuration the generic {@code *OutputAdapters()}
 * pipeline cannot set proactive {@code ETag} / {@code Last-Modified}
 * response headers — its source is the freshness-free domain object.
 * Instead the generated adapter overrides the terminal SPI operation
 * ({@code findById} / {@code save} / {@code updateById} /
 * {@code patchById}) to route through the input port's
 * {@code *Versioned} variant, which captures the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot}
 * inside the producing transaction. The override maps the carrier's
 * body to the response DTO and reads the freshness coordinates off
 * the carrier's snapshot, so the headers match the committed write
 * with no extra query. NONE-mode (SAME topology) entities never reach
 * this helper — they read the version straight off the body.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    OutputAdapterEmitter
 * @since  0.9.0
 */
final class ConditionalInputAdapterSupport {

    /** Local variable name for the captured carrier in the emitted bodies. */
    private static final String RESULT_VAR = "result";

    /** Snippet reading the body off the carrier. */
    private static final String RESULT_BODY = RESULT_VAR + ".body()";

    /** Snippet reading the version off the carrier's snapshot. */
    private static final String RESULT_VERSION = RESULT_VAR + ".snapshot().version()";

    /** Snippet reading the last-modified instant off the carrier's snapshot. */
    private static final String RESULT_LAST_MODIFIED = RESULT_VAR + ".snapshot().lastModifiedAt()";

    /** Parameter name for the inbound request body on the write overrides. */
    private static final String OBJECT_PARAM = "object";

    /** {@code ConditionalRequestSupport} helper for a no-store mutation reply. */
    private static final String OK_WITH_NO_STORE = "okWithNoStore";

    /** Local variable name for the guarded {@code toDomain(...)} result. */
    private static final String DOMAIN_VAR = "domain";

    /** The entity metadata. */
    private final EntityMetadata metadata;

    /** The injected Domain↔Dto mapper field name. */
    private final String dtoMapperField;

    /** The wildcard {@code ResponseEntity} return type of the overrides. */
    private final ParameterizedTypeName responseEntityWildcard;

    /**
     * Whether the HATEOAS controller wrap is downstream. When
     * {@code true}, the override emits the raw domain body so the
     * HATEOAS wrap can perform its own Domain→Dto mapping (the wrap
     * pattern-matches on the domain type to decide whether to
     * decorate); otherwise the override emits the wire DTO directly.
     */
    private final boolean hateoasEnabled;

    /** Resolved HTTP {@code Cache-Control} emission plan for the read reply. */
    private final CacheControlSpec cacheControl;

    /**
     * Creates a new conditional input-adapter support emitter with
     * HTTP caching disabled. Retained for tests + callers that have
     * not yet resolved a {@link CacheControlSpec}.
     *
     * @param metadata               the entity metadata.
     * @param dtoMapperField         the injected Domain↔Dto mapper
     *                               field name.
     * @param responseEntityWildcard the wildcard {@code ResponseEntity}
     *                               return type.
     * @param hateoasEnabled         whether the entity carries a
     *                               HATEOAS controller wrap.
     */
    ConditionalInputAdapterSupport(
        final EntityMetadata metadata, final String dtoMapperField, final ParameterizedTypeName responseEntityWildcard,
        final boolean hateoasEnabled) {

        this(metadata, dtoMapperField, responseEntityWildcard, hateoasEnabled, CacheControlSpec.disabled());
    }

    /**
     * Creates a new conditional input-adapter support emitter.
     *
     * @param metadata               the entity metadata.
     * @param dtoMapperField         the injected Domain Dto mapper
     *                               field name.
     * @param responseEntityWildcard the wildcard {@code ResponseEntity}
     *                               return type.
     * @param hateoasEnabled         whether the entity carries a
     *                               HATEOAS controller wrap.
     * @param cacheControl           the resolved HTTP cache-control
     *                               emission plan; drives the read
     *                               reply ({@code findById}) to use
     *                               the cached helper variant when
     *                               enabled.
     */
    ConditionalInputAdapterSupport(
        final EntityMetadata metadata, final String dtoMapperField, final ParameterizedTypeName responseEntityWildcard,
        final boolean hateoasEnabled, final CacheControlSpec cacheControl) {

        this.metadata = metadata;
        this.dtoMapperField = dtoMapperField;
        this.responseEntityWildcard = responseEntityWildcard;
        this.hateoasEnabled = hateoasEnabled;
        this.cacheControl = cacheControl;
    }

    /**
     * Returns {@code true} when the conditional reply overrides should
     * be emitted: a non-{@code SAME} topology (the response body omits
     * the version / audit columns) carrying at least one RFC 7232
     * validator.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the overrides are warranted.
     */
    static boolean isActive(final EntityMetadata metadata) {

        return !metadata.naming().dtoTypology().isSame() && (metadata.versioned() || metadata.auditable());
    }

    private String dtoBody() {

        if (hateoasEnabled) {

            return RESULT_BODY;
        }

        final String mapper = metadata.naming().dtoTypology().responseMapperMethod();

        if (mapper.isEmpty()) {

            return RESULT_BODY;
        }

        return dtoMapperField + "." + mapper + "(" + RESULT_BODY + ")";
    }

    /**
     * Adds the {@code findById} reply override that builds a
     * {@code 200 OK} response carrying the resource's {@code ETag} /
     * {@code Last-Modified} headers from the captured snapshot.
     *
     * @param builder the input-adapter class builder.
     */
    void addFindByIdOverride(final TypeSpec.Builder builder) {

        final MethodSpec.Builder method = operationBuilder("findById", metadata.boxedIdType(), "id").addStatement(
            "final $T<$T> $N = getInputPortFindById().findByIdVersioned(id)", SpringClassNames.VERSIONED_RESULT,
            domainType(), RESULT_VAR);

        if (cacheControl.enabled() && cacheControl.suppressCaching()) {

            method.addStatement(okStatement(OK_WITH_NO_STORE), SpringClassNames.CONDITIONAL_REQUEST_SUPPORT);
        } else if (cacheControl.enabled()) {

            method.addStatement(okCachedStatement(), SpringClassNames.CACHE_CONTROL_SUPPORT,
                cacheControl.maxAgeSeconds(), SpringClassNames.CACHE_SCOPE, cacheControl.scopeConstantName());
        } else {

            method.addStatement(okStatement("okWith"), SpringClassNames.CONDITIONAL_REQUEST_SUPPORT);
        }
        builder.addMethod(method.build());
    }

    /**
     * Adds the {@code save} reply override that builds a
     * {@code 201 Created} response carrying the resource's {@code ETag}
     * / {@code Last-Modified} headers and a {@code Location} URI.
     *
     * @param builder        the input-adapter class builder.
     * @param controllerType the generated controller type used to build
     *                       the {@code Location} URI.
     */
    void addSaveOverride(final TypeSpec.Builder builder, final ClassName controllerType) {

        builder.addMethod(operationBuilder("save", requestType(), OBJECT_PARAM)
            .addCode(
                DomainInvariantInputAdapterSupport.guardedLocal(domainType(), DOMAIN_VAR, dtoMapperField, OBJECT_PARAM))
            .addStatement("final $T<$T> $N = getInputPortSave().saveVersioned($N)", SpringClassNames.VERSIONED_RESULT,
                domainType(), RESULT_VAR, DOMAIN_VAR)
            .addStatement(
                "return $T.createdWith($T.fromController($T.class).path($S).buildAndExpand("
                    + RESULT_BODY
                    + ".getId()).toUri(), "
                    + dtoBody()
                    + ", "
                    + RESULT_VERSION
                    + ", "
                    + RESULT_LAST_MODIFIED
                    + ")",
                SpringClassNames.CONDITIONAL_REQUEST_SUPPORT, SpringClassNames.MVC_URI_COMPONENTS_BUILDER,
                controllerType, "/{id}")
            .build());
    }

    /**
     * Adds the {@code updateById} reply override that builds a
     * {@code 200 OK} / {@code no-store} response carrying the
     * resource's {@code ETag} / {@code Last-Modified} headers from the
     * post-update snapshot, forwarding the conditional precondition the
     * controller supplies.
     *
     * @param builder the input-adapter class builder.
     */
    void addUpdateByIdOverride(final TypeSpec.Builder builder) {

        builder.addMethod(operationBuilder("updateById", metadata.boxedIdType(), "id")
            .addParameter(ParameterSpec.builder(requestType(), OBJECT_PARAM).addModifiers(Modifier.FINAL).build())
            .addParameter(preconditionParam())
            .addCode(
                DomainInvariantInputAdapterSupport.guardedLocal(domainType(), DOMAIN_VAR, dtoMapperField, OBJECT_PARAM))
            .addStatement("final $T<$T> $N = getInputPortUpdateById().updateByIdVersioned(id, $L, precondition)",
                SpringClassNames.VERSIONED_RESULT, domainType(), RESULT_VAR, updatedDomain())
            .addStatement(okStatement(OK_WITH_NO_STORE), SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build());
    }

    // A request shape without an id (every DTO topology but the same-type and the single unified
    // DTO) leaves the mapped domain with none, and the update port refuses a model without the
    // path's id. The unconditional update adapter injects it; the conditional one has to as well,
    // or a versioned entity could not be replaced at all.
    private String updatedDomain() {

        if (metadata.naming().dtoTypology().isSame()
            || metadata.dtoContext().dtoConfig().mode() == DtoConfig.Mode.SINGLE) {

            return DOMAIN_VAR;
        }
        return DOMAIN_VAR + ".toBuilder().id(id).build()";
    }

    /**
     * Adds the {@code patchById} reply override that builds a
     * {@code 200 OK} / {@code no-store} response carrying the
     * resource's {@code ETag} / {@code Last-Modified} headers from the
     * post-patch snapshot, forwarding the conditional precondition the
     * controller supplies.
     *
     * @param builder the input-adapter class builder.
     */
    void addPatchByIdOverride(final TypeSpec.Builder builder) {

        builder.addMethod(operationBuilder("patchById", metadata.boxedIdType(), "id")
            .addParameter(ParameterSpec.builder(SpringClassNames.PATCH, "patch").addModifiers(Modifier.FINAL).build())
            .addParameter(preconditionParam())
            .addStatement(
                "final $T<$T> $N = getInputPortApplyPatchById().applyPatchByIdVersioned(id, patch, getPatchApplier(),"
                    + " precondition)",
                SpringClassNames.VERSIONED_RESULT, domainType(), RESULT_VAR)
            .addStatement(okStatement(OK_WITH_NO_STORE), SpringClassNames.CONDITIONAL_REQUEST_SUPPORT)
            .build());
    }

    private ParameterSpec preconditionParam() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT),
                "precondition")
            .addModifiers(Modifier.FINAL)
            .build();
    }

    private MethodSpec.Builder operationBuilder(
        final String name, final TypeName firstParamType, final String firstParamName) {

        return MethodSpec.methodBuilder(name)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(responseEntityWildcard)
            .addParameter(ParameterSpec.builder(firstParamType, firstParamName).addModifiers(Modifier.FINAL).build());
    }

    private String okStatement(final String helperMethod) {

        return "return $T."
            + helperMethod
            + "("
            + dtoBody()
            + ", "
            + RESULT_VERSION
            + ", "
            + RESULT_LAST_MODIFIED
            + ")";
    }

    private String okCachedStatement() {

        return "return $T.okWithCache("
            + dtoBody()
            + ", "
            + RESULT_VERSION
            + ", "
            + RESULT_LAST_MODIFIED
            + ", $LL, $T.$L)";
    }

    private ClassName domainType() {

        return DomainTypes.domainOf(metadata);
    }

    private ClassName requestType() {

        return DomainTypes.requestOf(metadata);
    }
}
