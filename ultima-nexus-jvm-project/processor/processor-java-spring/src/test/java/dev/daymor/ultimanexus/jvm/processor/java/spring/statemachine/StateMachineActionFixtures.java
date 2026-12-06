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

package dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadataBuilder;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;

/**
 * Shared probe entity and actions for the tests of the action state guard:
 * an {@code Order} with a {@code reference} and a {@code status} driven by a
 * {@code DRAFT → SUBMITTED} state machine.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StateMachineActionFixtures {

    /** The package the probe entity lives in. */
    public static final String PACKAGE_NAME = "com.example";

    /** The canonical processor name. */
    public static final String PROCESSOR_NAME = "test.Processor";

    /** The rendered refusal every guarded use case throws. */
    public static final String REFUSAL = "TransitionRejectedException";

    /** The rendered statement throwing the refusal. */
    public static final String THROW_REFUSAL = "throw new " + REFUSAL;

    /** The state field. */
    public static final String STATUS = "status";

    /** The receiver every rendered merge starts from. */
    public static final String MERGE_START = "entity.toBuilder()";

    /** The rendered merge assignment copying the state from the method's result. */
    public static final String STATE_FROM_RESULT = ".status(mapped.getStatus())";

    /** The rendered merge assignment writing the transition's declared target. */
    public static final String STATE_FROM_TARGET = ".status(OrderStatus.SUBMITTED)";

    /** The rendered merge assignment copying the non-state field. */
    public static final String REFERENCE_FROM_RESULT = ".reference(mapped.getReference())";

    /** The state-machine event the transition-backed action drives. */
    public static final String SUBMIT = "submit";

    /** The probe entity's simple name. */
    private static final String ENTITY_NAME = "Order";

    /** The probe entity type. */
    private static final ClassName ENTITY = ClassName.get(PACKAGE_NAME, ENTITY_NAME);

    /** The state enum type. */
    private static final ClassName ORDER_STATUS = ClassName.get(PACKAGE_NAME, "OrderStatus");

    /** The probe entity's identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** An empty guard or member value. */
    private static final String EMPTY = "";

    private StateMachineActionFixtures() {

        // Not instantiable
    }

    /**
     * Returns the probe entity driven by a state machine.
     *
     * @return the metadata.
     */
    public static EntityMetadata stateMachineOrder() {

        return order(new StateMachineDescriptor(STATUS, ORDER_STATUS, false, List.of(submitTransition())),
            PersistenceFlags.NONE);
    }

    /**
     * Returns the same probe entity with no state machine.
     *
     * @return the metadata.
     */
    public static EntityMetadata plainOrder() {

        return order(StateMachineDescriptor.NONE, PersistenceFlags.NONE);
    }

    /**
     * Returns the same probe entity with no state machine, declaring the given business actions.
     *
     * @param  actions the actions the entity declares.
     * @return         the metadata.
     */
    public static EntityMetadata plainOrderWith(final List<ActionDescriptor> actions) {

        return baseOrder(StateMachineDescriptor.NONE, PersistenceFlags.NONE, DtoContext.DEFAULT)
            .actions(ActionCatalog.of(actions))
            .build();
    }

    /**
     * Returns the same probe entity with no state machine, owned by the
     * {@code owner} property.
     *
     * @return the metadata.
     */
    public static EntityMetadata ownedOrder() {

        return order(StateMachineDescriptor.NONE, PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "owner", List.of(), true, EMPTY, EMPTY)));
    }

    /**
     * Returns the same probe entity with no state machine and {@code @Secured} on.
     *
     * @return the metadata.
     */
    public static EntityMetadata securedOrder() {

        return order(StateMachineDescriptor.NONE, PersistenceFlags.NONE,
            new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, SecurityConfig.bare(), ObservedConfig.disabled(),
                LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled()));
    }

    /**
     * Returns the {@code DRAFT → SUBMITTED} transition backed by the
     * {@code submit} method.
     *
     * @return the transition.
     */
    public static TransitionDescriptor submitTransition() {

        return new TransitionDescriptor("DRAFT", SUBMIT, "SUBMITTED", EMPTY, SUBMIT);
    }

    /**
     * Returns a zero-argument action of the given shape calling
     * {@code methodName}.
     *
     * @param  methodName the user's method.
     * @param  shape      the action shape.
     * @return            the action.
     */
    public static ActionDescriptor action(final String methodName, final ActionShape shape) {

        return ActionDescriptor.of(methodName, shape, List.of(), ENTITY,
            new ActionEndpoint(methodName, "POST", EMPTY, List.of(), false, EMPTY, "AUTO"));
    }

    /**
     * Returns the rendered merge of the loaded entity with the given builder
     * assignments, in order.
     *
     * @param  assignments the rendered builder calls, e.g.
     *                     {@link #REFERENCE_FROM_RESULT}.
     * @return             the rendered {@code entity.toBuilder()...build()}.
     */
    public static String merge(final String... assignments) {

        return MERGE_START + String.join("", assignments) + ".build()";
    }

    /**
     * Returns the rendered source of one method of a generated file — from
     * its declaration to the next {@code @Override} or the end of the file —
     * with imports resolved and whitespace collapsed to single spaces.
     *
     * @param  file the generated file.
     * @param  name the method name.
     * @return      the method's normalised source.
     */
    public static String methodSource(final JavaFile file, final String name) {

        final String rendered = file.toString().replaceAll("\\s+", " ");
        final int start = rendered.indexOf(' ' + name + '(');

        if (start < 0) {

            throw new AssertionError("no method " + name + " in " + rendered);
        }
        final int end = rendered.indexOf("@Override", start);

        if (end < 0) {

            return rendered.substring(start);
        }
        return rendered.substring(start, end);
    }

    private static EntityMetadata order(final StateMachineDescriptor stateMachine, final PersistenceFlags flags) {

        return order(stateMachine, flags, DtoContext.DEFAULT);
    }

    private static EntityMetadata order(
        final StateMachineDescriptor stateMachine, final PersistenceFlags flags, final DtoContext dtoContext) {

        return baseOrder(stateMachine, flags, dtoContext).build();
    }

    private static EntityMetadataBuilder baseOrder(
        final StateMachineDescriptor stateMachine, final PersistenceFlags flags, final DtoContext dtoContext) {

        final List<PropertyDescriptor> properties
            = List.of(property("reference", TypeName.get(String.class)), property(STATUS, ORDER_STATUS));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ENTITY, ENTITY)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/orders")
            .persistence("orders", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", EMPTY),
                PersistenceConfig.EMPTY)
            .dtoContext(dtoContext)
            .stateMachine(stateMachine);
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }
}
