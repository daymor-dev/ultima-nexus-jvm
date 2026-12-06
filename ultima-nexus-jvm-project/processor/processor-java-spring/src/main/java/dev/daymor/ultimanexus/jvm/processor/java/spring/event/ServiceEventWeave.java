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

package dev.daymor.ultimanexus.jvm.processor.java.spring.event;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventOperation;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;
import dev.daymor.ultimanexus.jvm.processor.java.spring.CompareAndSetSurface;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.JdkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.OwnedRowClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.WriteSeam;

/**
 * Codegen helper that weaves a domain-event publish call into the
 * generated service's write overrides when the entity carries
 * {@code @Events}.
 *
 * <p>
 * For each published lifecycle change the weave emits an
 * {@code @Override} of the inherited {@code Service*} default that
 * captures the super-call result, publishes the matching
 * {@code {Entity}<Change>Event} through the injected
 * {@code dev.daymor.ultimanexus.jvm.application.contract.event.EventPublisherPort},
 * and returns the captured value. The publish call runs inside the
 * write transaction, so a consumer bound to
 * {@code @TransactionalEventListener(AFTER_COMMIT)} only observes
 * changes that committed.
 * </p>
 *
 * <p>
 * The save and update overrides target the <em>versioned</em> methods,
 * because those are the single seam both write entry points reach: the
 * plain {@code save} / {@code updateById} defaults delegate to them and
 * discard the freshness snapshot. Weaving the plain methods instead
 * would leave an entity whose controller asks for a snapshot — one
 * carrying conditional-request support — publishing no create or update
 * event at all, since its adapter only ever calls the versioned form.
 * </p>
 *
 * <p>
 * The compare-and-set write, {@code updateByIdIf}, publishes the update event
 * only when the store matched a row: a write that did not happen changed
 * nothing to announce.
 * </p>
 *
 * <p>
 * The {@code deleteById} weave loads the entity snapshot through the
 * service's find-by-id surface before deleting so the
 * {@code DeletedEvent} can carry it. When the entity exposes no
 * find-by-id surface the delete event cannot capture a snapshot and is
 * skipped (recorded in {@link #skippedDelete()} so the caller can
 * warn) — the deletion itself is unaffected.
 * </p>
 *
 * <p>
 * A store-free messaging entity gets no weave at all: its output adapter
 * <em>is</em> the write, and it publishes the matching lifecycle event itself.
 * Publishing again from the service would deliver every change twice to each
 * consumer.
 * </p>
 *
 * <p>
 * The weave runs ahead of the cache and observation weaves and records
 * each overridden method name in {@link #overriddenMethods()}. When the
 * entity is also cached, the event weave carries the cache annotation
 * the cache weave would have emitted (supplied by the caller) so a
 * single override preserves both behaviours; the cache weave then skips
 * the event-owned method.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Internal
public final class ServiceEventWeave {

    /** Field name of the injected event publisher port. */
    public static final String EVENT_PUBLISHER_FIELD = "eventPublisher";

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

    /** Declares the result of a three-argument call to the port's own default. */
    private static final String THREE_ARGUMENT_SUPER_RESULT = "final $T $N = $T.super.$N($N, $N, $N)";

    /** The statement capturing the super-call result of a write taking four arguments. */
    private static final String FOUR_ARGUMENT_SUPER_RESULT = "final $T $N = $T.super.$N($N, $N, $N, $N)";

    /** The lambda parameter holding the model a compare-and-set write stored. */
    private static final String WRITTEN_LOCAL = "written";

    /** The captured delete snapshot local. */
    private static final String SNAPSHOT_LOCAL = "snapshot";

    /** Publish statement template: {@code eventPublisher.publish(new <Event>(<arg>))}. */
    private static final String PUBLISH_TEMPLATE = "$N.publish(new $T($N))";

    /** Publish template for a versioned result: {@code eventPublisher.publish(new <Event>(<result>.body()))}. */
    private static final String PUBLISH_BODY_TEMPLATE = "$N.publish(new $T($N.body()))";

    /** Return-captured-result statement template. */
    private static final String RETURN_TEMPLATE = "return $N";

    /** The set of method names this weave overrode. */
    private final Set<String> overridden = new LinkedHashSet<>();

    /** {@code true} when a delete event was requested but no find-by-id surface was available. */
    private boolean deleteSkipped;

    /**
     * Returns whether the entity will need the event-publisher field
     * injected through the service constructor — i.e. it carries
     * {@code @Events} publishing at least one lifecycle change for which
     * the matching CRUD operation is exposed, and its output adapter is not
     * a store-free messaging producer that already publishes each change.
     *
     * @param  metadata the entity metadata.
     * @return          whether the service needs the publisher field.
     */
    public static boolean willNeedPublisher(final EntityMetadata metadata) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();

        if (!events.publishesAny() || RelayedEventOutput.publishesEachWrite(metadata)) {

            return false;
        }
        final CrudOperationSet ops = metadata.operations();
        return publishes(events, EventOperation.CREATED, ops.hasSave())
            || publishes(events, EventOperation.UPDATED, ops.hasUpdateById())
            || publishes(events, EventOperation.DELETED, ops.hasDeleteById());
    }

    /**
     * Returns whether a {@code DELETED} event is requested but cannot be
     * emitted because the entity exposes no find-by-id surface to load
     * the snapshot — the condition the processor warns about.
     *
     * @param  metadata the entity metadata.
     * @return          {@code true} when the delete event will be
     *                  skipped.
     */
    public static boolean wouldSkipDelete(final EntityMetadata metadata) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();
        final CrudOperationSet ops = metadata.operations();
        return publishes(events, EventOperation.DELETED, ops.hasDeleteById())
            && !hasFindByIdSurface(ops)
            && !RelayedEventOutput.publishesEachWrite(metadata);
    }

    /**
     * Emits the event-publishing write overrides on the generated
     * service builder. A no-op when {@code @Events} is absent.
     *
     * @param builder     the service class builder.
     * @param metadata    the entity metadata.
     * @param cacheLookup supplies the cache annotation (or {@code null})
     *                    for each write method so a single override
     *                    preserves caching alongside publishing.
     */
    public void addEventOverrides(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CacheAnnotationLookup cacheLookup) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();

        if (!events.publishesAny() || RelayedEventOutput.publishesEachWrite(metadata)) {

            return;
        }
        final CrudOperationSet ops = metadata.operations();
        final ClassName domain = DomainTypes.domainOf(metadata);

        if (publishes(events, EventOperation.CREATED, ops.hasSave())) {

            builder.addMethod(buildSaveOverride(metadata, domain, cacheLookup.cacheAnnotationFor(WriteSeam.SAVE)));
            overridden.add(WriteSeam.SAVE);
        }

        if (publishes(events, EventOperation.UPDATED, ops.hasUpdateById())) {

            builder.addMethod(
                buildUpdateOverride(metadata, domain, cacheLookup.cacheAnnotationFor(WriteSeam.UPDATE_BY_ID)));
            overridden.add(WriteSeam.UPDATE_BY_ID);
        }

        if (publishes(events, EventOperation.UPDATED, CompareAndSetSurface.offeredBy(metadata))) {

            builder.addMethod(buildConditionalUpdateOverride(metadata, domain,
                cacheLookup.cacheAnnotationFor(CompareAndSetSurface.METHOD), false));
            overridden.add(CompareAndSetSurface.METHOD);
            builder.addMethod(buildConditionalUpdateOverride(metadata, domain,
                cacheLookup.cacheAnnotationFor(CompareAndSetSurface.FIELDS_METHOD), true));
            overridden.add(CompareAndSetSurface.FIELDS_METHOD);
        }

        if (publishes(events, EventOperation.DELETED, ops.hasDeleteById())) {

            addDeleteOverride(builder, metadata, domain, cacheLookup.cacheAnnotationFor(DELETE_BY_ID), ops);
        }
    }

    /**
     * Returns the set of method names this weave emitted as overrides so
     * the cache and observation weaves skip them.
     *
     * @return an unmodifiable, insertion-ordered view of the overridden
     *         method names.
     */
    public Set<String> overriddenMethods() {

        return Collections.unmodifiableSet(overridden);
    }

    /**
     * Returns whether a {@code DELETED} event was requested but skipped
     * because the entity exposes no find-by-id surface to snapshot.
     *
     * @return {@code true} when the delete event was skipped.
     */
    public boolean skippedDelete() {

        return deleteSkipped;
    }

    private MethodSpec buildSaveOverride(
        final EntityMetadata metadata, final ClassName domain, final @Nullable AnnotationSpec cacheAnnotation) {

        final ClassName eventType = eventClassName(metadata, EventOperation.CREATED);
        final TypeName versioned = WriteSeam.versionedResultOf(domain);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(WriteSeam.SAVE)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versioned)
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        return method
            .addStatement("final $T $N = $T.super.$N($N)", versioned, RESULT_LOCAL,
                OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_SAVE), WriteSeam.SAVE, MODEL_PARAM)
            .addStatement(PUBLISH_BODY_TEMPLATE, EVENT_PUBLISHER_FIELD, eventType, RESULT_LOCAL)
            .addStatement(RETURN_TEMPLATE, RESULT_LOCAL)
            .build();
    }

    private MethodSpec buildUpdateOverride(
        final EntityMetadata metadata, final ClassName domain, final @Nullable AnnotationSpec cacheAnnotation) {

        final ClassName eventType = eventClassName(metadata, EventOperation.UPDATED);
        final TypeName versioned = WriteSeam.versionedResultOf(domain);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(WriteSeam.UPDATE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(versioned)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(preconditionType(), PRECONDITION_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        return method
            .addStatement(THREE_ARGUMENT_SUPER_RESULT, versioned, RESULT_LOCAL,
                OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_UPDATE_BY_ID), WriteSeam.UPDATE_BY_ID,
                ID_PARAM, MODEL_PARAM, PRECONDITION_PARAM)
            .addStatement(PUBLISH_BODY_TEMPLATE, EVENT_PUBLISHER_FIELD, eventType, RESULT_LOCAL)
            .addStatement(RETURN_TEMPLATE, RESULT_LOCAL)
            .build();
    }

    // The event follows the write only when the row matched: an empty result is a write that did not happen,
    // and publishing for it would announce a change nobody made. The field-selecting write announces the row as
    // stored, which the store returns whole.
    private MethodSpec buildConditionalUpdateOverride(
        final EntityMetadata metadata, final ClassName domain, final @Nullable AnnotationSpec cacheAnnotation,
        final boolean byFields) {

        final ClassName eventType = eventClassName(metadata, EventOperation.UPDATED);
        final TypeName written = ParameterizedTypeName.get(SpringClassNames.OPTIONAL, domain);
        final String methodName;

        if (byFields) {

            methodName = CompareAndSetSurface.FIELDS_METHOD;
        } else {

            methodName = CompareAndSetSurface.METHOD;
        }
        final MethodSpec.Builder method = MethodSpec.methodBuilder(methodName)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(written)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec
                .builder(SpringClassNames.FILTER_REQUEST, CompareAndSetSurface.EXPECTED_PARAM, Modifier.FINAL)
                .build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);

        if (byFields) {

            method
                .addParameter(
                    ParameterSpec
                        .builder(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)),
                            CompareAndSetSurface.FIELDS_PARAM, Modifier.FINAL)
                        .build())
                .addStatement(FOUR_ARGUMENT_SUPER_RESULT, written, RESULT_LOCAL,
                    OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_UPDATE_BY_ID_IF),
                    CompareAndSetSurface.FIELDS_METHOD, ID_PARAM, CompareAndSetSurface.EXPECTED_PARAM, MODEL_PARAM,
                    CompareAndSetSurface.FIELDS_PARAM);
        } else {

            method.addStatement(THREE_ARGUMENT_SUPER_RESULT, written, RESULT_LOCAL,
                OwnedRowClassNames.serviceOf(metadata, SpringClassNames.SERVICE_UPDATE_BY_ID_IF),
                CompareAndSetSurface.METHOD, ID_PARAM, CompareAndSetSurface.EXPECTED_PARAM, MODEL_PARAM);
        }
        return method
            .addStatement("$N.ifPresent($N -> $N.publish(new $T($N)))", RESULT_LOCAL, WRITTEN_LOCAL,
                EVENT_PUBLISHER_FIELD, eventType, WRITTEN_LOCAL)
            .addStatement(RETURN_TEMPLATE, RESULT_LOCAL)
            .build();
    }

    private void addDeleteOverride(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final ClassName domain,
        final @Nullable AnnotationSpec cacheAnnotation, final CrudOperationSet ops) {

        if (!hasFindByIdSurface(ops)) {

            deleteSkipped = true;
            return;
        }
        final ClassName eventType = eventClassName(metadata, EventOperation.DELETED);
        final MethodSpec.Builder method = MethodSpec.methodBuilder(DELETE_BY_ID)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(preconditionType(), PRECONDITION_PARAM, Modifier.FINAL).build());
        applyCacheAnnotation(method, cacheAnnotation);
        builder.addMethod(method
            .addStatement("final $T $N = getOutputPortFindById().findById($N).orElse(null)", domain, SNAPSHOT_LOCAL,
                ID_PARAM)
            .addStatement("$T.super.$N($N, $N)", SpringClassNames.SERVICE_DELETE_BY_ID, DELETE_BY_ID, ID_PARAM,
                PRECONDITION_PARAM)
            .beginControlFlow("if ($N != null)", SNAPSHOT_LOCAL)
            .addStatement(PUBLISH_TEMPLATE, EVENT_PUBLISHER_FIELD, eventType, SNAPSHOT_LOCAL)
            .endControlFlow()
            .build());
        overridden.add(DELETE_BY_ID);
    }

    private static ParameterizedTypeName preconditionType() {

        return ParameterizedTypeName.get(JdkClassNames.PREDICATE, SpringClassNames.VERSION_SNAPSHOT);
    }

    private static void applyCacheAnnotation(final MethodSpec.Builder method, final @Nullable AnnotationSpec cache) {

        if (cache != null) {

            method.addAnnotation(cache);
        }
    }

    private static ClassName eventClassName(final EntityMetadata metadata, final EventOperation operation) {

        final String eventPackage = metadata.packageName() + '.' + EntityEventRecordGenerator.EVENT_SUBPACKAGE;
        return ClassName.get(eventPackage,
            EntityEventRecordGenerator.eventSimpleName(metadata.entitySimpleName(), operation));
    }

    private static
        boolean publishes(final EventsConfig events, final EventOperation operation, final boolean operationExposed) {

        return events.publishes(operation) && operationExposed;
    }

    private static boolean hasFindByIdSurface(final CrudOperationSet ops) {

        return ops.hasFindById() || ops.hasPatchById();
    }

    /**
     * Supplies the cache annotation (or {@code null}) the event weave
     * carries onto a write override so a single method preserves both
     * caching and event publishing.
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
