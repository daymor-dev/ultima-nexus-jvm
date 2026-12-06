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

package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.action.ActionShape;
import dev.daymor.ultimanexus.jvm.processor.java.spring.statemachine.StateMachineActionFixtures;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactivePlainActionUseCaseGenerator}: the use case each action shape gets on the reactive
 * stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactivePlainActionUseCaseGeneratorTest {

    /** The write the use case ends in. */
    private static final String UPDATE_BY_ID = "updateById(";

    /** The collaborator a use case that writes holds. */
    private static final String WRITE_TRANSACTION = "WriteTransaction";

    /** The scoped load of an owned entity. */
    private static final String FIND_IN_SCOPE = "findById(actionScope, command.id())";

    /** The probe action's method. */
    private static final String RETITLE = "retitle";

    @Test
    void shouldLoadMutateAndUpdateInOneTransactionWhenActionMutatesItself() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.SELF_MUTATION);

        assertThat(source).contains("implements ReactiveInputPortAction<UUID, Order, OrderRetitleCommand, Order>")
            .contains("ReactorFlow.toFlow(writeTransaction.run(")
            .contains("findById(command.id())")
            .contains("switchIfEmpty(Mono.error(new NotFoundException(Order.class, command.id())))")
            .contains(UPDATE_BY_ID + "entity.getId(), entity.toBuilder()")
            .doesNotContain(".save(");
    }

    @Test
    void shouldRefuseTheStateBeforeTheUpdateWhenEntityHasStateMachine() {

        final String source = source(StateMachineActionFixtures.stateMachineOrder(), ActionShape.SELF_MUTATION);

        assertThat(source).contains("return Mono.error(new " + StateMachineActionFixtures.REFUSAL);
        assertThat(source.indexOf(StateMachineActionFixtures.REFUSAL)).isLessThan(source.indexOf(UPDATE_BY_ID));
    }

    @Test
    void shouldCompleteEmptyAndWriteNothingWhenActionIsVoid() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.VOID);

        assertThat(source).contains("implements ReactiveInputPortAction<UUID, Order, OrderRetitleCommand, Void>")
            .contains("Mono.<Void>empty()")
            .doesNotContain(UPDATE_BY_ID)
            .doesNotContain(WRITE_TRANSACTION);
    }

    @Test
    void shouldEmitTheResultWithoutWritingWhenActionQueries() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.QUERY);

        assertThat(source).contains("Mono.justOrEmpty(source.retitle())")
            .doesNotContain(UPDATE_BY_ID)
            .doesNotContain(WRITE_TRANSACTION);
    }

    @Test
    void shouldBuildAndSaveInOneTransactionWhenActionIsStaticFactory() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.STATIC_FACTORY);

        assertThat(source).contains("implements ReactiveInputPortFactoryAction<Order, OrderRetitleCommand, Order>")
            .contains("writeTransaction.run(Mono.defer(")
            .contains("final Order source = Order.retitle()")
            .contains("getReactiveOutputPortSave().save(entity)");
    }

    @Test
    void shouldReachNoStoreWhenActionIsStaticQuery() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.STATIC_QUERY);

        assertThat(source).contains("implements ReactiveInputPortStaticQueryAction<OrderRetitleCommand, Order>")
            .contains("Mono.fromCallable(() -> Order.retitle())")
            .doesNotContain("OutputPort")
            .doesNotContain(WRITE_TRANSACTION)
            .doesNotContain("ActionMapper");
    }

    @Test
    void shouldRunTheFilteredWriteSeriesUnderTheCapWhenActionIsBulk() {

        final String source = source(StateMachineActionFixtures.plainOrder(), ActionShape.BULK_MUTATION);

        assertThat(source).contains("implements ReactiveInputPortBulkAction<UUID, Order, OrderRetitleCommand>")
            .contains("ReactiveFilteredWrites.<UUID, Order, Order>run(")
            .contains("findAll(filterOf(command), query)")
            .contains("updateById(row.getId(), applyTo(row, command))")
            .contains("BulkLimits.of(maxAffectedRows(), maxAffectedRows(), Map.of(), BulkSafety.OFF)")
            .contains("return 10_000;");
    }

    @Test
    void shouldLoadAndWriteInsideTheWritableScopeWhenAnOwnedEntityIsMutated() {

        final String source = source(StateMachineActionFixtures.ownedOrder(), ActionShape.SELF_MUTATION);

        assertThat(source).contains("ownershipScopeResolver.scopeFor(ownershipPolicy)")
            .contains("final OwnershipScope actionScope = scope.writable();")
            .contains(FIND_IN_SCOPE)
            .contains("updateById(actionScope, entity.getId(), entity.toBuilder()")
            .contains("ownershipRegistry.policyFor(\"Order\").orElseThrow()");
    }

    @Test
    void shouldLoadInsideTheReadScopeWhenAnOwnedEntityIsQueried() {

        final String source = source(StateMachineActionFixtures.ownedOrder(), ActionShape.QUERY);

        assertThat(source).contains("final OwnershipScope actionScope = scope;")
            .contains(FIND_IN_SCOPE)
            .doesNotContain(".writable()");
    }

    private static String source(final EntityMetadata metadata, final ActionShape shape) {

        return new ReactivePlainActionUseCaseGenerator(metadata, StateMachineActionFixtures.action(RETITLE, shape),
            new ActionNaming(metadata), StateMachineActionFixtures.PROCESSOR_NAME).generate()
            .toString()
            .replaceAll("\\s+", " ");
    }
}
