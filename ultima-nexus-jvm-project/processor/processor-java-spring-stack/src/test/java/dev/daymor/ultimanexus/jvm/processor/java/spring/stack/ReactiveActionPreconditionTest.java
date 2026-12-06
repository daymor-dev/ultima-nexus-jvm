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

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionCatalog;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionEndpoint;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.StateMachineDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveActionPrecondition}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveActionPreconditionTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Shipment";

    /** The action's method name. */
    private static final String SHIP = "ship";

    /** What a refusal of an owned entity names. */
    private static final String OWNED = "@OwnedBy";

    /** The UUID id type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** A reactive REST plan over R2DBC. */
    private static final AdapterPlan REACTIVE
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));

    /** A blocking REST plan over JPA. */
    private static final AdapterPlan BLOCKING
        = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

    /** A configuration in which the entity is filterable. */
    private static final QueryConfig FILTERABLE = QueryConfig.countOnly(PACKAGE_NAME, ENTITY_NAME);

    @Test
    void shouldAcceptPlainInstanceActionOnReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.SELF_MUTATION, false, false), REACTIVE, false, environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptEveryShapeOnNotOwnedFilterableReactiveEntity() {

        final List<ActionShape> refused = Arrays.stream(ActionShape.values())
            .filter(shape -> !check(action(shape, false, false), REACTIVE, false, new FakeSourceEnvironment()))
            .toList();

        assertThat(refused).isEmpty();
    }

    @Test
    void shouldRefuseAsyncActionOnReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.SELF_MUTATION, true, false), REACTIVE, false, environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@Action ship on reactive entity Shipment")
            .contains("async")
            .contains("ReactiveJobHandler");
    }

    @Test
    void shouldAcceptIdempotentActionOnReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.SELF_MUTATION, false, true), REACTIVE, false, environment);

        assertThat(ok).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseStaticFactoryOnOwnedReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.STATIC_FACTORY, false, false), REACTIVE, true, environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(OWNED);
    }

    @Test
    void shouldRefuseBulkActionOnOwnedReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.BULK_MUTATION, false, false), REACTIVE, true, environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(OWNED);
    }

    @Test
    void shouldAcceptInstanceActionOnOwnedReactiveEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(action(ActionShape.SELF_MUTATION, false, false), REACTIVE, true, environment)).isTrue();
    }

    @Test
    void shouldRefuseBulkActionOnReactiveEntityThatIsNotFilterable() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final EntityMetadata metadata = metadata(action(ActionShape.BULK_MUTATION, false, false), REACTIVE, false,
            CrudOperationSet.of("SAVE", "FIND_BY_ID"));

        final boolean ok = ReactiveActionPrecondition.check(metadata, QueryConfig.disabled(), type(), environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@Queryable(filterable = true)");
    }

    @Test
    void shouldRefuseRowActionOnReactiveEntityWithoutAnR2dbcStore() {

        final AdapterPlan storeFree
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.noneOf(OutputAdapterKind.class));
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean ok = check(action(ActionShape.SELF_MUTATION, false, false), storeFree, false, environment);

        assertThat(ok).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@PersistR2dbc");
    }

    @Test
    void shouldAcceptStaticQueryOnReactiveEntityWithoutAnR2dbcStore() {

        final AdapterPlan storeFree
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.noneOf(OutputAdapterKind.class));

        assertThat(check(action(ActionShape.STATIC_QUERY, false, false), storeFree, false, new FakeSourceEnvironment()))
            .isTrue();
    }

    @Test
    void shouldAcceptEveryActionOnBlockingEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        assertThat(check(action(ActionShape.BULK_MUTATION, true, true), BLOCKING, true, environment)).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static boolean check(
        final ActionDescriptor action, final AdapterPlan plan, final boolean owned,
        final FakeSourceEnvironment environment) {

        return ReactiveActionPrecondition.check(metadata(action, plan, owned), FILTERABLE, type(), environment);
    }

    private static FakeSourceType type() {

        return FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of());
    }

    private static ActionDescriptor action(final ActionShape shape, final boolean async, final boolean idempotent) {

        final String asyncMode;

        if (async) {

            asyncMode = "POLL";
        } else {

            asyncMode = "";
        }
        final ActionEndpoint endpoint = new ActionEndpoint(SHIP, "POST", "", List.of(), idempotent, asyncMode, "");
        return ActionDescriptor.of(SHIP, shape, List.of(), TypeName.get(String.class), endpoint);
    }

    private static EntityMetadata metadata(final ActionDescriptor action, final AdapterPlan plan, final boolean owned) {

        return metadata(action, plan, owned, CrudOperationSet.all());
    }

    private static EntityMetadata metadata(
        final ActionDescriptor action, final AdapterPlan plan, final boolean owned, final CrudOperationSet operations) {

        final PersistenceFlags flags;

        if (owned) {

            flags = PersistenceFlags.withOwnership(false, false, false,
                new OwnershipConfig(true, "owner", List.of(), true, "", ""));
        } else {

            flags = PersistenceFlags.NONE;
        }
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, "/shipments")
            .persistence("shipment", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .actions(ActionCatalog.of(List.of(action)))
            .stateMachine(StateMachineDescriptor.NONE)
            .build();
    }
}
