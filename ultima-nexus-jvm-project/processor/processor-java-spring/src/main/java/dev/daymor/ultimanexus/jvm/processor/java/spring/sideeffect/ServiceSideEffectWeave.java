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

package dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JdkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.WriteSeam;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ai.AiEnrichRenderer;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.EntityEventRecordGenerator;
import dev.daymor.ultimanexus.jvm.processor.java.spring.event.SpringEventClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.http.SpringHttpClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.notification.NotificationSendRenderer;

/**
 * Codegen helper that weaves a store-keeping side-effect into the generated
 * service's write overrides when the entity keeps a relational store and also
 * declares a driven side-effect.
 *
 * <p>
 * The entity persists through its relational output port with the full CRUD
 * surface; for each write the service captures the persisted result and runs
 * the side-effect around it — an AI enrichment (the model result is written
 * into a field and re-persisted), an outbound HTTP call to a downstream
 * service, or a domain-event publish. The timing matches each side-effect's
 * consistency need: the AI enrichment is a database mutation, so it runs inside
 * the write transaction and commits atomically with the row; the HTTP call runs
 * <em>after</em> commit through an {@code AfterCommitRunner}, so a slow or
 * failing downstream service never holds the database transaction open or rolls
 * the persisted write back; the event publish is handed to the
 * {@code EventPublisherPort}, whose default delivery is after-commit (or a
 * transactional outbox).
 * </p>
 *
 * <p>
 * The weave runs ahead of the event, cache, and observation weaves and records
 * each overridden method in {@link #overriddenMethods()} so they compose into a
 * single override. When the entity also carries {@code @Events}, the requested
 * lifecycle publish is emitted from this same override (the event weave then
 * skips the method); a store-keeping messaging entity publishes the lifecycle
 * event directly. The cache annotation the cache weave would have emitted is
 * carried onto the override through the supplied lookup.
 * </p>
 *
 * {@snippet :
 *
 * ServiceSideEffectWeave weave = new ServiceSideEffectWeave(effects);
 * weave.addSideEffectOverrides(serviceBuilder, metadata, cacheLookup);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
@SuppressWarnings("PMD.TooManyMethods")
public final class ServiceSideEffectWeave {

    /** Field name of the injected AI completion port. */
    public static final String AI_COMPLETION_FIELD = "aiCompletionPort";

    /** Field name of the injected AI structured port. */
    public static final String AI_STRUCTURED_FIELD = "aiStructuredPort";

    /** Field name of the injected HTTP client port. */
    public static final String HTTP_CLIENT_FIELD = "httpClient";

    /** Field name of the injected after-commit runner. */
    public static final String AFTER_COMMIT_FIELD = "afterCommitRunner";

    /** Field name of the injected notification port. */
    public static final String NOTIFICATION_FIELD = "notificationPort";

    /** Field name of the injected event publisher port. */
    public static final String EVENT_PUBLISHER_FIELD = "sideEffectEventPublisher";

    /** Method name constant: {@code deleteById}. */
    private static final String DELETE_BY_ID = "deleteById";

    /** The {@code id} parameter name. */
    private static final String ID_PARAM = "id";

    /** The {@code model} parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The optimistic-lock precondition parameter name. */
    private static final String PRECONDITION_PARAM = "precondition";

    /** The captured super-call result local. */
    private static final String RESULT_LOCAL = "result";

    /** The captured delete snapshot local. */
    private static final String SNAPSHOT_LOCAL = "snapshot";

    /** The AI-result local. */
    private static final String AI_RESULT = "aiResult";

    /** The enriched-model local. */
    private static final String ENRICHED_LOCAL = "enriched";

    /** The captured versioned super-call result local. */
    private static final String VERSIONED_LOCAL = "versioned";

    /** Unwraps the versioned result's body into the local the side-effect chain works on. */
    private static final String UNWRAP_BODY = "final $T $N = $N.body()";

    /** Rewraps the (possibly enriched) body with the snapshot the write captured. */
    private static final String RETURN_VERSIONED = "return new $T<>($N, $N.snapshot())";

    /** The resolved side-effects. */
    private final StoreKeepingSideEffects effects;

    /** The set of method names this weave overrode. */
    private final Set<String> overridden = new LinkedHashSet<>();

    /** {@code true} when a delete side-effect was requested but no find-by-id surface was available. */
    private boolean deleteSkipped;

    /**
     * Creates a weave for the given store-keeping side-effects.
     *
     * @param storeKeepingSideEffects the resolved side-effects.
     */
    public ServiceSideEffectWeave(final StoreKeepingSideEffects storeKeepingSideEffects) {

        this.effects = storeKeepingSideEffects;
    }

    /**
     * Returns whether the entity declares any store-keeping side-effect, so the
     * service generator drives this weave instead of the plain event weave.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when a store-keeping side-effect is present.
     */
    public static boolean isPresent(final EntityMetadata metadata) {

        return StoreKeepingSideEffects.of(metadata).isPresent();
    }

    /**
     * Emits the store-keeping write overrides and returns the method names this
     * weave owns so the cache and observation weaves skip them.
     *
     * @param  builder     the service class builder.
     * @param  metadata    the entity metadata.
     * @param  cacheLookup supplies the cache annotation for each write method.
     * @return             the overridden method names.
     */
    public static Set<String> weave(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CacheAnnotationLookup cacheLookup) {

        final ServiceSideEffectWeave weave = new ServiceSideEffectWeave(StoreKeepingSideEffects.of(metadata));
        weave.addSideEffectOverrides(builder, metadata, cacheLookup);
        return weave.overriddenMethods();
    }

    /**
     * Emits the store-keeping write overrides on the generated service builder.
     * A no-op when the entity declares no store-keeping side-effect.
     *
     * @param builder     the service class builder.
     * @param metadata    the entity metadata.
     * @param cacheLookup supplies the cache annotation (or {@code null}) for
     *                    each write method so a single override preserves
     *                    caching alongside the side-effect.
     */
    public void addSideEffectOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CacheAnnotationLookup cacheLookup) {

        if (!effects.isPresent()) {

            return;
        }
        final CrudOperationSet ops = metadata.operations();
        final ClassName domain = DomainTypes.domainOf(metadata);

        if (ops.hasSave()) {

            builder.addMethod(buildSaveOverride(metadata, domain, cacheLookup.cacheAnnotationFor(WriteSeam.SAVE)));
            overridden.add(WriteSeam.SAVE);
        }

        if (ops.hasUpdateById()) {

            builder.addMethod(
                buildUpdateOverride(metadata, domain, cacheLookup.cacheAnnotationFor(WriteSeam.UPDATE_BY_ID)));
            overridden.add(WriteSeam.UPDATE_BY_ID);
        }

        if (ops.hasDeleteById() && publishesDelete(metadata)) {

            addDeleteOverride(builder, metadata, domain, cacheLookup.cacheAnnotationFor(DELETE_BY_ID), ops);
        }
    }

    /**
     * Returns whether the service needs the AI completion port injected.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when a free-text AI enrichment is present.
     */
    public static boolean willNeedAiCompletionPort(final EntityMetadata metadata) {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(metadata);
        return effects.hasAiEnrich() && !AiEnrichRenderer.isStructured(metadata);
    }

    /**
     * Returns whether the service needs the AI structured port injected.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when a typed AI enrichment is present.
     */
    public static boolean willNeedAiStructuredPort(final EntityMetadata metadata) {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(metadata);
        return effects.hasAiEnrich() && AiEnrichRenderer.isStructured(metadata);
    }

    /**
     * Returns whether the service needs the HTTP client port injected.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when an HTTP call side-effect is present.
     */
    public static boolean willNeedHttpClientPort(final EntityMetadata metadata) {

        return StoreKeepingSideEffects.of(metadata).hasHttpCall();
    }

    /**
     * Returns whether the service needs the event publisher port injected for a
     * store-keeping side-effect (messaging publish, or an {@code @Events}
     * publish folded into a side-effect override).
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when an event publish runs from a side-effect
     *                  override.
     */
    public static boolean willNeedEventPublisher(final EntityMetadata metadata) {

        final StoreKeepingSideEffects effects = StoreKeepingSideEffects.of(metadata);
        return effects.isPresent()
            && (effects.hasMessagingPublish() || metadata.dtoContext().eventsConfig().publishesAny());
    }

    /**
     * Returns whether the service needs the notification port injected.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when a notification send side-effect is
     *                  present.
     */
    public static boolean willNeedNotificationPort(final EntityMetadata metadata) {

        return StoreKeepingSideEffects.of(metadata).hasNotificationSend();
    }

    /**
     * Injects the collaborators each store-keeping side-effect needs into the
     * generated service constructor — the AI completion or structured port, the
     * HTTP client port, the notification port, and the event publisher port as
     * required.
     *
     * <p>
     * The after-commit runner is injected once for whichever side-effects defer
     * to it, so an entity declaring both an HTTP call and a notification send
     * does not receive a duplicate constructor parameter.
     * </p>
     *
     * @param builder            the service class builder.
     * @param constructorBuilder the service constructor builder.
     * @param metadata           the entity metadata.
     */
    public static void addSideEffectDependencies(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder, final EntityMetadata metadata) {

        if (willNeedAiCompletionPort(metadata)) {

            addInjectedPort(builder, constructorBuilder, AiEnrichRenderer.completionPortType(), AI_COMPLETION_FIELD);
        }

        if (willNeedAiStructuredPort(metadata)) {

            addInjectedPort(builder, constructorBuilder, AiEnrichRenderer.structuredPortType(), AI_STRUCTURED_FIELD);
        }

        if (willNeedHttpClientPort(metadata)) {

            addInjectedPort(builder, constructorBuilder, SpringHttpClassNames.HTTP_CLIENT_PORT, HTTP_CLIENT_FIELD);
        }

        if (willNeedNotificationPort(metadata)) {

            addInjectedPort(builder, constructorBuilder, NotificationSendRenderer.portType(), NOTIFICATION_FIELD);
        }

        if (willNeedHttpClientPort(metadata) || willNeedNotificationPort(metadata)) {

            addInjectedPort(builder, constructorBuilder, SpringHttpClassNames.AFTER_COMMIT_RUNNER, AFTER_COMMIT_FIELD);
        }

        if (willNeedEventPublisher(metadata)) {

            addInjectedPort(builder, constructorBuilder, SpringEventClassNames.EVENT_PUBLISHER_PORT,
                EVENT_PUBLISHER_FIELD);
        }
    }

    private static void addInjectedPort(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructorBuilder, final ClassName portType,
        final String fieldName) {

        builder.addField(FieldSpec.builder(portType, fieldName, Modifier.PRIVATE, Modifier.FINAL).build());
        constructorBuilder.addParameter(ParameterSpec.builder(portType, fieldName).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", fieldName, fieldName);
    }

    /**
     * Returns the set of method names this weave emitted as overrides so the
     * event, cache, and observation weaves skip them.
     *
     * @return an unmodifiable, insertion-ordered view of the overridden method
     *         names.
     */
    public Set<String> overriddenMethods() {

        return Collections.unmodifiableSet(overridden);
    }

    /**
     * Returns whether a delete side-effect was requested but skipped because
     * the entity exposes no find-by-id surface to snapshot.
     *
     * @return {@code true} when the delete side-effect was skipped.
     */
    public boolean skippedDelete() {

        return deleteSkipped;
    }

    private MethodSpec buildSaveOverride(
        final EntityMetadata metadata, final ClassName domain, final @Nullable AnnotationSpec cacheAnnotation) {

        final TypeName versioned = WriteSeam.versionedResultOf(domain);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(WriteSeam.SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versioned)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        method.addStatement("final $T $N = $T.super.$N($N)", versioned, VERSIONED_LOCAL,
            OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_SAVE), WriteSeam.SAVE, MODEL_PARAM);
        method.addStatement(UNWRAP_BODY, domain, RESULT_LOCAL, VERSIONED_LOCAL);
        method.addCode(writeBody(metadata, domain, EventOperation.CREATED));
        return method.build();
    }

    private MethodSpec buildUpdateOverride(
        final EntityMetadata metadata, final ClassName domain, final @Nullable AnnotationSpec cacheAnnotation) {

        final TypeName versioned = WriteSeam.versionedResultOf(domain);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(WriteSeam.UPDATE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versioned)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(preconditionType(), PRECONDITION_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        method.addStatement("final $T $N = $T.super.$N($N, $N, $N)", versioned, VERSIONED_LOCAL,
            OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_UPDATE_BY_ID), WriteSeam.UPDATE_BY_ID,
            ID_PARAM, MODEL_PARAM, PRECONDITION_PARAM);
        method.addStatement(UNWRAP_BODY, domain, RESULT_LOCAL, VERSIONED_LOCAL);
        method.addCode(writeBody(metadata, domain, EventOperation.UPDATED));
        return method.build();
    }

    private void addDeleteOverride(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ClassName domain,
        final @Nullable AnnotationSpec cacheAnnotation, final CrudOperationSet ops) {

        if (!hasFindByIdSurface(ops)) {

            deleteSkipped = true;
            return;
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder(DELETE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(preconditionType(), PRECONDITION_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        method.addStatement("final $T $N = getOutputPortFindById().findById($N).orElse(null)", domain, SNAPSHOT_LOCAL,
            ID_PARAM);
        method.addStatement("$T.super.$N($N, $N)", SpringClassNames.SERVICE_DELETE_BY_ID, DELETE_BY_ID, ID_PARAM,
            PRECONDITION_PARAM);
        method.beginControlFlow("if ($N != null)", SNAPSHOT_LOCAL);
        method.addCode(deleteSideEffects(metadata, SNAPSHOT_LOCAL));
        method.endControlFlow();
        builder.addMethod(method.build());
        overridden.add(DELETE_BY_ID);
    }

    private CodeBlock writeBody(final EntityMetadata metadata, final ClassName domain, final EventOperation operation) {

        final CodeBlock.Builder body = CodeBlock.builder();
        String returnVar = RESULT_LOCAL;

        if (effects.hasAiEnrich()) {

            appendAiEnrich(body, metadata, domain);
            returnVar = ENRICHED_LOCAL;
        }

        if (effects.hasHttpCall()) {

            appendHttpCall(body, metadata, operation, returnVar);
        }

        if (effects.hasNotificationSend()) {

            NotificationSendRenderer.appendDeferredSend(body, metadata, returnVar, AFTER_COMMIT_FIELD,
                NOTIFICATION_FIELD);
        }

        if (publishes(metadata, operation)) {

            appendPublish(body, metadata, operation, returnVar);
        }
        body.addStatement(RETURN_VERSIONED, SpringClassNames.VERSIONED_RESULT, returnVar, VERSIONED_LOCAL);
        return body.build();
    }

    private void appendAiEnrich(final CodeBlock.Builder body, final EntityMetadata metadata, final ClassName domain) {

        AiEnrichRenderer.appendEnrich(body, metadata, domain, new AiEnrichRenderer.AiEnrichNames(RESULT_LOCAL,
            AI_RESULT, ENRICHED_LOCAL, AI_COMPLETION_FIELD, AI_STRUCTURED_FIELD));
    }

    private void appendHttpCall(
        final CodeBlock.Builder body, final EntityMetadata metadata, final EventOperation operation,
        final String source) {

        final String service = metadata.adapterPlan().httpService();
        final String path = httpPath(metadata);

        if (operation == EventOperation.CREATED) {

            body.addStatement("$N.run(() -> $N.send($T.of($T.POST, $S, $S, $N), $T.class))", AFTER_COMMIT_FIELD,
                HTTP_CLIENT_FIELD, SpringHttpClassNames.HTTP_REQUEST, SpringHttpClassNames.HTTP_METHOD, service, path,
                source, DomainTypes.domainOf(metadata));
        } else {

            body.addStatement("$N.run(() -> $N.send($T.of($T.PUT, $S, $S + $N.getId(), $N), $T.class))",
                AFTER_COMMIT_FIELD, HTTP_CLIENT_FIELD, SpringHttpClassNames.HTTP_REQUEST,
                SpringHttpClassNames.HTTP_METHOD, service, path + "/", source, source, DomainTypes.domainOf(metadata));
        }
    }

    private CodeBlock deleteSideEffects(final EntityMetadata metadata, final String source) {

        final CodeBlock.Builder body = CodeBlock.builder();

        if (effects.hasHttpCall()) {

            final String service = metadata.adapterPlan().httpService();
            final String path = httpPath(metadata);
            body.addStatement("$N.run(() -> $N.send($T.of($T.DELETE, $S, $S + $N.getId(), null), $T.class))",
                AFTER_COMMIT_FIELD, HTTP_CLIENT_FIELD, SpringHttpClassNames.HTTP_REQUEST,
                SpringHttpClassNames.HTTP_METHOD, service, path + "/", source, DomainTypes.domainOf(metadata));
        }

        if (effects.hasNotificationSend()) {

            NotificationSendRenderer.appendDeferredSend(body, metadata, source, AFTER_COMMIT_FIELD, NOTIFICATION_FIELD);
        }

        if (publishes(metadata, EventOperation.DELETED)) {

            appendPublish(body, metadata, EventOperation.DELETED, source);
        }
        return body.build();
    }

    private void appendPublish(
        final CodeBlock.Builder body, final EntityMetadata metadata, final EventOperation operation,
        final String source) {

        body.addStatement("$N.publish(new $T($N))", EVENT_PUBLISHER_FIELD, eventClassName(metadata, operation), source);
    }

    private boolean publishes(final EntityMetadata metadata, final EventOperation operation) {

        return effects.hasMessagingPublish() || metadata.dtoContext().eventsConfig().publishes(operation);
    }

    private boolean publishesDelete(final EntityMetadata metadata) {

        return effects.hasHttpCall() || effects.hasNotificationSend() || publishes(metadata, EventOperation.DELETED);
    }

    private static String httpPath(final EntityMetadata metadata) {

        final String path = metadata.adapterPlan().httpPath();

        if (path == null) {

            return "";
        }
        return path;
    }

    private static ClassName eventClassName(final EntityMetadata metadata, final EventOperation operation) {

        final String eventPackage = metadata.packageName() + '.' + EntityEventRecordGenerator.EVENT_SUBPACKAGE;
        return ClassName.get(eventPackage,
            EntityEventRecordGenerator.eventSimpleName(metadata.entitySimpleName(), operation));
    }

    private static ParameterizedTypeName preconditionType() {

        return ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT);
    }

    private static void applyCacheAnnotation(final MethodSpec.Builder method, final @Nullable AnnotationSpec cache) {

        if (cache != null) {

            method.addAnnotation(cache);
        }
    }

    private static boolean hasFindByIdSurface(final CrudOperationSet ops) {

        return ops.hasFindById() || ops.hasPatchById();
    }

    /**
     * Supplies the cache annotation (or {@code null}) the side-effect weave
     * carries onto a write override so a single method preserves both caching
     * and the side-effect.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @FunctionalInterface
    public interface CacheAnnotationLookup {

        /** A lookup that contributes no cache annotation. */
        CacheAnnotationLookup NONE = method -> null;

        /**
         * Returns the cache annotation for the given write method, or
         * {@code null} when the entity is not cached.
         *
         * @param  method the write method name (save / updateById /
         *                deleteById).
         * @return        the cache annotation, or {@code null}.
         */
        @Nullable
        AnnotationSpec cacheAnnotationFor(String method);
    }
}
