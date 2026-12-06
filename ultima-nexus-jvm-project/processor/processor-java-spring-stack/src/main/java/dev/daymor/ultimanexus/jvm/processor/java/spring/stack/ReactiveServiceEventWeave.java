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

import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Codegen helper that weaves a reactive domain-event publish into the
 * generated reactive service's write overrides when the entity carries
 * {@code @Events}.
 *
 * <p>
 * The reactive peer of {@code ServiceEventWeave}. The reactive service
 * inherits {@code save} / {@code updateById} / {@code deleteById} as
 * transactional defaults that return
 * {@link java.util.concurrent.Flow.Publisher}; this weave overrides each
 * requested one, chains the write's result into a publish step, and returns
 * the captured value.
 * </p>
 *
 * <p>
 * Each override runs the write and the publish in one transaction through the
 * service's inherited {@code transactional(...)}, and the inherited write it
 * wraps joins that same transaction. The publish goes through the neutral
 * {@code ReactiveEventPublisherPort} and is taken back with
 * {@code ReactorFlow.toMono}, which subscribes the port's own Reactor chain —
 * so the publish sees the transaction and every
 * {@code @TransactionalEventListener(AFTER_COMMIT)} consumer, the audit trail
 * among them, fires on commit and not at all on rollback.
 * </p>
 *
 * <p>
 * The {@code deleteById} weave loads the entity through the reactive
 * find-by-id output port before deleting, so the {@code DeletedEvent} can
 * carry the removed snapshot; when the entity exposes no find-by-id surface
 * the delete event cannot be built and is skipped, exactly as on the
 * blocking stack. The deletion itself is unaffected.
 * </p>
 *
 * <p>
 * That load is routed through the not-found guard rather than used directly.
 * An id addressing no row makes the find complete <em>empty</em>, and
 * {@code flatMap} on an empty source emits nothing — so the weave would skip
 * the delete, skip the event, and complete successfully, answering
 * {@code 204} for an entity that never existed. Erroring on the empty load
 * keeps the woven override answering {@code 404} like the un-woven service
 * it replaces.
 * </p>
 *
 * <p>
 * A store-free reactive messaging entity gets no weave: its output adapter
 * <em>is</em> the write and publishes each lifecycle event itself, so a
 * service publish would deliver every change twice.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ReactiveServiceEventWeave {

    /** The event sub-package under the entity package. */
    private static final String EVENT_SUBPACKAGE = "event";

    /** The generated created-event class-name suffix. */
    private static final String CREATED_EVENT_SUFFIX = "CreatedEvent";

    /** The generated updated-event class-name suffix. */
    private static final String UPDATED_EVENT_SUFFIX = "UpdatedEvent";

    /** The generated deleted-event class-name suffix. */
    private static final String DELETED_EVENT_SUFFIX = "DeletedEvent";

    /** The injected reactive event-publisher field name. */
    private static final String PUBLISHER_FIELD = "eventPublisher";

    /** The shared publish-then-return tail both the save and update weaves end with. */
    private static final String PUBLISH_AND_RETURN_TAIL
        = ".flatMap($N -> $T.toMono($N.publish(new $T($N))).thenReturn($N))))";

    /** The {@code id} parameter name. */
    private static final String ID_PARAM = "id";

    /** The compare-and-set condition parameter name. */
    private static final String EXPECTED_PARAM = "expected";

    /** The caller's scope an owned write is narrowed by. */
    private static final String SCOPE_PARAM = "scope";

    /** The {@code model} parameter name. */
    private static final String MODEL_PARAM = "model";

    /** The captured write-result local. */
    private static final String SAVED_LOCAL = "saved";

    /** The captured delete snapshot local. */
    private static final String SNAPSHOT_LOCAL = "removed";

    /** The generated service's save. */
    private static final String SAVE_METHOD = "save";

    /** The generated service's replacement by id. */
    private static final String UPDATE_BY_ID_METHOD = "updateById";

    /** The generated service's compare-and-set write. */
    private static final String UPDATE_BY_ID_IF_METHOD = "updateByIdIf";

    /** The generated service's field-selecting compare-and-set write. */
    private static final String UPDATE_FIELDS_BY_ID_IF_METHOD = "updateFieldsByIdIf";

    /** The field-selection parameter's name. */
    private static final String FIELDS_PARAM = "fields";

    /** The generated service's delete by id. */
    private static final String DELETE_BY_ID_METHOD = "deleteById";

    /** Opens a delete that first reads the row it announces. */
    private static final String DELETE_HEAD = "return transactional($T.toFlow($T.toMono($T.orNotFound(";

    /** Publishes the deletion once the row is gone, and closes the delete. */
    private static final String PUBLISH_DELETED_TAIL = ".then($T.toMono($N.publish(new $T($N)))))))";

    /** The entity metadata driving the weave. */
    private final EntityMetadata metadata;

    /**
     * Creates a reactive event weave for the entity.
     *
     * @param entityMetadata the entity metadata.
     */
    ReactiveServiceEventWeave(final EntityMetadata entityMetadata) {

        this.metadata = entityMetadata;
    }

    /**
     * Returns whether the entity needs the reactive event-publisher field
     * injected — it carries {@code @Events} publishing at least one
     * lifecycle change whose CRUD operation is exposed.
     *
     * @return whether the reactive service needs the publisher field.
     */
    boolean needsPublisher() {

        final EventsConfig events = metadata.dtoContext().eventsConfig();

        if (!events.publishesAny() || publishedByOutputAdapter()) {

            return false;
        }
        final CrudOperationSet ops = metadata.operations();
        return ReactiveEventSurface.savePublishes(events, ops)
            || ReactiveEventSurface.updatePublishes(events, ops)
            || ReactiveEventSurface.patchPublishes(events, ops)
            || ReactiveEventSurface.deletePublishes(events, ops);
    }

    /**
     * Emits the reactive event-publishing write overrides on the service
     * builder. A no-op when {@code @Events} publishes nothing applicable.
     *
     * @param builder the reactive service class builder.
     */
    void addEventOverrides(final TypeSpec.Builder builder) {

        final EventsConfig events = metadata.dtoContext().eventsConfig();

        if (!events.publishesAny() || publishedByOutputAdapter()) {

            return;
        }
        final CrudOperationSet ops = metadata.operations();
        final ClassName domain = DomainTypes.domainOf(metadata);

        if (metadata.owned()) {

            new OwnedOverrides(domain).addTo(builder, events, ops);
        } else {

            addUnownedOverrides(builder, events, ops, domain);
        }
    }

    private void addUnownedOverrides(
        final TypeSpec.Builder builder, final EventsConfig events, final CrudOperationSet ops, final ClassName domain) {

        if (ReactiveEventSurface.savePublishes(events, ops)) {

            builder.addMethod(saveOverride(domain));
        }

        if (ReactiveEventSurface.updatePublishes(events, ops)) {

            builder.addMethod(updateOverride(domain));
        }

        if (ReactiveEventSurface.updatePublishes(events, ops) && offersCompareAndSet()) {

            builder.addMethod(conditionalUpdateOverride(domain)).addMethod(conditionalFieldsOverride(domain));
        }

        if (ReactiveEventSurface.patchPublishes(events, ops)) {

            builder.addMethod(ReactivePatchEventOverride.unowned(metadata, domain));
        }

        if (ReactiveEventSurface.deletePublishes(events, ops) && ReactiveEventSurface.hasFindByIdSurface(ops)) {

            builder.addMethod(deleteOverride());
        }
    }

    private MethodSpec saveOverride(final ClassName domain) {

        return MethodSpec.methodBuilder(SAVE_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(domain))
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addStatement("return transactional($T.toFlow($T.toMono($T.super.save($N))" + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_SAVE, MODEL_PARAM, SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW,
                PUBLISHER_FIELD, eventType(CREATED_EVENT_SUFFIX), SAVED_LOCAL, SAVED_LOCAL)
            .build();
    }

    private MethodSpec updateOverride(final ClassName domain) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(domain))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addStatement(
                "return transactional($T.toFlow($T.toMono($T.super.updateById($N, $N))" + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID, ID_PARAM, MODEL_PARAM, SAVED_LOCAL,
                ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD, eventType(UPDATED_EVENT_SUFFIX), SAVED_LOCAL,
                SAVED_LOCAL)
            .build();
    }

    // The event follows the write only when the row matched: an empty result is a write that did not
    // happen, and publishing for it would announce a change nobody made.
    private MethodSpec conditionalUpdateOverride(final ClassName domain) {

        return MethodSpec.methodBuilder(UPDATE_BY_ID_IF_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(domain))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, EXPECTED_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addStatement(
                "return transactional($T.toFlow($T.toMono($T.super.updateByIdIf($N, $N, $N))" + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF, ID_PARAM, EXPECTED_PARAM, MODEL_PARAM,
                SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD, eventType(UPDATED_EVENT_SUFFIX),
                SAVED_LOCAL, SAVED_LOCAL)
            .build();
    }

    // The field-selecting write announces the row as stored, which the store returns whole.
    private MethodSpec conditionalFieldsOverride(final ClassName domain) {

        return MethodSpec.methodBuilder(UPDATE_FIELDS_BY_ID_IF_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(domain))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addParameter(
                ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, EXPECTED_PARAM, Modifier.FINAL).build())
            .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
            .addParameter(fieldsParameter())
            .addStatement(
                "return transactional($T.toFlow($T.toMono($T.super.updateFieldsByIdIf($N, $N, $N, $N))"
                    + PUBLISH_AND_RETURN_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF, ID_PARAM, EXPECTED_PARAM, MODEL_PARAM,
                FIELDS_PARAM, SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD,
                eventType(UPDATED_EVENT_SUFFIX), SAVED_LOCAL, SAVED_LOCAL)
            .build();
    }

    private static ParameterSpec fieldsParameter() {

        return ParameterSpec
            .builder(ParameterizedTypeName.get(SpringClassNames.SET, ClassName.get(String.class)), FIELDS_PARAM,
                Modifier.FINAL)
            .build();
    }

    private MethodSpec deleteOverride() {

        return MethodSpec.methodBuilder(DELETE_BY_ID_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(flowOf(ClassName.get(Void.class)))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
            .addStatement(
                DELETE_HEAD
                    + "getReactiveOutputPortFindById().findById($N), getModelClass(), $N))"
                    + ".flatMap($N -> $T.toMono($T.super.deleteById($N))"
                    + PUBLISH_DELETED_TAIL,
                ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                ReactiveStackClassNames.REACTIVE_NOT_FOUND_GUARD, ID_PARAM, ID_PARAM, SNAPSHOT_LOCAL,
                ReactorClassNames.REACTOR_FLOW, ReactiveStackClassNames.REACTIVE_SERVICE_DELETE_BY_ID, ID_PARAM,
                ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD, eventType(DELETED_EVENT_SUFFIX), SNAPSHOT_LOCAL)
            .build();
    }

    private static TypeName flowOf(final TypeName element) {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), element);
    }

    private ClassName eventType(final String suffix) {

        return ClassName.get(metadata.packageName() + '.' + EVENT_SUBPACKAGE, metadata.entitySimpleName() + suffix);
    }

    private boolean publishedByOutputAdapter() {

        return metadata.adapterPlan().hasReactiveMessagingOutput() && !metadata.adapterPlan().hasRelationalStore();
    }

    // Mirrors the service generator's rule: only an unowned R2DBC entity's service implements the plain
    // compare-and-set interface the override delegates to.
    private boolean offersCompareAndSet() {

        return metadata.adapterPlan().hasR2dbcOutput() && !metadata.owned();
    }

    /**
     * The overrides of an owned entity's service. It implements the
     * scope-taking write interfaces, and its endpoints call those: weaving the
     * unscoped methods would name interfaces the service does not implement,
     * and would publish nothing for the calls the endpoints actually make.
     */
    private final class OwnedOverrides {

        /** The domain type the overrides write and return. */
        private final ClassName domain;

        OwnedOverrides(final ClassName domainType) {

            this.domain = domainType;
        }

        void addTo(final TypeSpec.Builder builder, final EventsConfig events, final CrudOperationSet ops) {

            if (ReactiveEventSurface.savePublishes(events, ops)) {

                builder.addMethod(save());
            }

            if (ReactiveEventSurface.updatePublishes(events, ops)) {

                builder.addMethod(update());
            }

            if (ReactiveEventSurface.updatePublishes(events, ops) && metadata.adapterPlan().hasR2dbcOutput()) {

                builder.addMethod(conditionalUpdate()).addMethod(conditionalFields());
            }

            if (ReactiveEventSurface.patchPublishes(events, ops)) {

                builder.addMethod(ReactivePatchEventOverride.owned(metadata, domain));
            }

            if (ReactiveEventSurface.deletePublishes(events, ops) && ReactiveEventSurface.hasFindByIdSurface(ops)) {

                builder.addMethod(delete());
            }
        }

        private MethodSpec save() {

            return scoped(SAVE_METHOD).returns(flowOf(domain))
                .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
                .addStatement(
                    "return transactional($T.toFlow($T.toMono($T.super.save($N, $N))" + PUBLISH_AND_RETURN_TAIL,
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactiveStackClassNames.REACTIVE_SERVICE_SAVE_OWNED, SCOPE_PARAM, MODEL_PARAM, SAVED_LOCAL,
                    ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD, eventType(CREATED_EVENT_SUFFIX), SAVED_LOCAL,
                    SAVED_LOCAL)
                .build();
        }

        private MethodSpec update() {

            return scoped(UPDATE_BY_ID_METHOD).returns(flowOf(domain))
                .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
                .addStatement(
                    "return transactional($T.toFlow($T.toMono($T.super.updateById($N, $N, $N))"
                        + PUBLISH_AND_RETURN_TAIL,
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactiveStackClassNames.REACTIVE_SERVICE_WRITE_BY_ID_OWNED, SCOPE_PARAM, ID_PARAM, MODEL_PARAM,
                    SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD, eventType(UPDATED_EVENT_SUFFIX),
                    SAVED_LOCAL, SAVED_LOCAL)
                .build();
        }

        private MethodSpec conditionalUpdate() {

            return scoped(UPDATE_BY_ID_IF_METHOD).returns(flowOf(domain))
                .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
                .addParameter(
                    ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, EXPECTED_PARAM, Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
                .addStatement(
                    "return transactional($T.toFlow($T.toMono($T.super.updateByIdIf($N, $N, $N, $N))"
                        + PUBLISH_AND_RETURN_TAIL,
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF_OWNED, SCOPE_PARAM, ID_PARAM,
                    EXPECTED_PARAM, MODEL_PARAM, SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD,
                    eventType(UPDATED_EVENT_SUFFIX), SAVED_LOCAL, SAVED_LOCAL)
                .build();
        }

        private MethodSpec conditionalFields() {

            return scoped(UPDATE_FIELDS_BY_ID_IF_METHOD).returns(flowOf(domain))
                .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
                .addParameter(
                    ParameterSpec.builder(SpringClassNames.FILTER_REQUEST, EXPECTED_PARAM, Modifier.FINAL).build())
                .addParameter(ParameterSpec.builder(domain, MODEL_PARAM, Modifier.FINAL).build())
                .addParameter(fieldsParameter())
                .addStatement(
                    "return transactional($T.toFlow($T.toMono($T.super.updateFieldsByIdIf($N, $N, $N, $N, $N))"
                        + PUBLISH_AND_RETURN_TAIL,
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactiveStackClassNames.REACTIVE_SERVICE_UPDATE_BY_ID_IF_OWNED, SCOPE_PARAM, ID_PARAM,
                    EXPECTED_PARAM, MODEL_PARAM, FIELDS_PARAM, SAVED_LOCAL, ReactorClassNames.REACTOR_FLOW,
                    PUBLISHER_FIELD, eventType(UPDATED_EVENT_SUFFIX), SAVED_LOCAL, SAVED_LOCAL)
                .build();
        }

        // The snapshot is read in the same writable scope the delete narrows on, so a row the caller may
        // only read is absent to both and answers 404 rather than publishing a deletion that did not happen.
        private MethodSpec delete() {

            return scoped(DELETE_BY_ID_METHOD).returns(flowOf(ClassName.get(Void.class)))
                .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM, Modifier.FINAL).build())
                .addStatement(
                    DELETE_HEAD
                        + "getReactiveOutputPortFindByIdOwned().findById($N.writable(), $N), getModelClass(), $N))"
                        + ".flatMap($N -> $T.toMono($T.super.deleteById($N, $N))"
                        + PUBLISH_DELETED_TAIL,
                    ReactorClassNames.REACTOR_FLOW, ReactorClassNames.REACTOR_FLOW,
                    ReactiveStackClassNames.REACTIVE_NOT_FOUND_GUARD, SCOPE_PARAM, ID_PARAM, ID_PARAM, SNAPSHOT_LOCAL,
                    ReactorClassNames.REACTOR_FLOW, ReactiveStackClassNames.REACTIVE_SERVICE_WRITE_BY_ID_OWNED,
                    SCOPE_PARAM, ID_PARAM, ReactorClassNames.REACTOR_FLOW, PUBLISHER_FIELD,
                    eventType(DELETED_EVENT_SUFFIX), SNAPSHOT_LOCAL)
                .build();
        }

        private MethodSpec.Builder scoped(final String name) {

            return MethodSpec.methodBuilder(name)
                .addAnnotation(Override.class)
                .addModifiers(Modifier.PUBLIC)
                .addParameter(
                    ParameterSpec.builder(R2dbcClassNames.OWNERSHIP_SCOPE, SCOPE_PARAM, Modifier.FINAL).build());
        }
    }
}
