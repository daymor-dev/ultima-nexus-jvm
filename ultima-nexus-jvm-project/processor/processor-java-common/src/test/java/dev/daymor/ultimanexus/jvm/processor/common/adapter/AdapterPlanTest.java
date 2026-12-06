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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AiCapability;
import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdapterPlanTest {

    @Test
    void shouldExposeRestAndJpaForTheDefaultPlan() {

        assertThat(AdapterPlan.DEFAULT.hasRestInput()).isTrue();
        assertThat(AdapterPlan.DEFAULT.hasJpaOutput()).isTrue();
        assertThat(AdapterPlan.DEFAULT.hasMessagingInput()).isFalse();
        assertThat(AdapterPlan.DEFAULT.hasMessagingOutput()).isFalse();
    }

    @Test
    void shouldReportMessagingWhenMessagingAdaptersChosen() {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.MESSAGING));

        assertThat(plan.hasMessagingInput()).isTrue();
        assertThat(plan.hasMessagingOutput()).isTrue();
        assertThat(plan.hasRestInput()).isFalse();
        assertThat(plan.hasJpaOutput()).isFalse();
    }

    @Test
    void shouldCarryBothAdaptersOnOneSideWhenChosen() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST, InputAdapterKind.MESSAGING),
            EnumSet.of(OutputAdapterKind.JPA));

        assertThat(plan.hasRestInput()).isTrue();
        assertThat(plan.hasMessagingInput()).isTrue();
        assertThat(plan.hasJpaOutput()).isTrue();
    }

    @Test
    void shouldDefensivelyCopyTheInputSetSoExternalMutationDoesNotLeak() {

        final Set<InputAdapterKind> mutable = EnumSet.of(InputAdapterKind.REST);
        final AdapterPlan plan = new AdapterPlan(mutable, EnumSet.of(OutputAdapterKind.JPA));

        mutable.add(InputAdapterKind.MESSAGING);

        assertThat(plan.inputs()).containsExactly(InputAdapterKind.REST);
    }

    @Test
    void shouldRejectMutationOfTheStoredSets() {

        assertThatThrownBy(() -> AdapterPlan.DEFAULT.inputs().add(InputAdapterKind.MESSAGING))
            .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> AdapterPlan.DEFAULT.outputs().add(OutputAdapterKind.MESSAGING))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldAcceptAnEmptyAdapterSet() {

        final AdapterPlan plan
            = new AdapterPlan(EnumSet.noneOf(InputAdapterKind.class), EnumSet.of(OutputAdapterKind.JPA));

        assertThat(plan.inputs()).isEmpty();
        assertThat(plan.hasRestInput()).isFalse();
    }

    @Test
    void shouldCarryEveryMessagingOperationWhenScopeIsEmpty() {

        final AdapterPlan plan = AdapterPlan.DEFAULT;

        assertThat(plan.messagingOperations()).isEmpty();
        assertThat(plan.carriesMessagingOperation(CrudOperation.SAVE)).isTrue();
        assertThat(plan.carriesMessagingOperation(CrudOperation.UPDATE_BY_ID)).isTrue();
        assertThat(plan.carriesMessagingOperation(CrudOperation.DELETE_BY_ID)).isTrue();
    }

    @Test
    void shouldCarryOnlyTheNamedMessagingOperationsWhenScopeIsNonEmpty() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.of(CrudOperation.SAVE));

        assertThat(plan.messagingOperations()).containsExactly(CrudOperation.SAVE);
        assertThat(plan.carriesMessagingOperation(CrudOperation.SAVE)).isTrue();
        assertThat(plan.carriesMessagingOperation(CrudOperation.UPDATE_BY_ID)).isFalse();
        assertThat(plan.carriesMessagingOperation(CrudOperation.DELETE_BY_ID)).isFalse();
    }

    @Test
    void shouldDefensivelyCopyTheMessagingOperationScopeSoExternalMutationDoesNotLeak() {

        final Set<CrudOperation> mutable = EnumSet.of(CrudOperation.SAVE);
        final AdapterPlan plan
            = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA), mutable);

        mutable.add(CrudOperation.DELETE_BY_ID);

        assertThat(plan.messagingOperations()).containsExactly(CrudOperation.SAVE);
        assertThat(plan.carriesMessagingOperation(CrudOperation.DELETE_BY_ID)).isFalse();
    }

    @Test
    void shouldRejectMutationOfTheStoredMessagingOperationScope() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING),
            EnumSet.of(OutputAdapterKind.JPA), EnumSet.of(CrudOperation.SAVE));

        assertThatThrownBy(() -> plan.messagingOperations().add(CrudOperation.DELETE_BY_ID))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldReportStoreFreeAiWhenAiHasNoStore() {

        final AdapterPlan plan = aiPlan(false);

        assertThat(plan.hasStoreFreeAi()).isTrue();
        assertThat(plan.hasStoreKeepingAi()).isFalse();
        assertThat(plan.hasStoreFreeOutput()).isTrue();
        assertThat(plan.hasStoreKeepingSideEffect()).isFalse();
    }

    @Test
    void shouldReportStoreKeepingAiWhenAiPairedWithStore() {

        final AdapterPlan plan = aiPlan(true);

        assertThat(plan.hasStoreKeepingAi()).isTrue();
        assertThat(plan.hasStoreFreeAi()).isFalse();
        assertThat(plan.hasStoreFreeOutput()).isFalse();
        assertThat(plan.hasStoreKeepingSideEffect()).isTrue();
    }

    @Test
    void shouldReportStoreKeepingHttpWhenHttpPairedWithStore() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST),
            EnumSet.of(OutputAdapterKind.HTTP, OutputAdapterKind.JPA));

        assertThat(plan.hasStoreKeepingHttp()).isTrue();
        assertThat(plan.hasStoreFreeOutput()).isFalse();
        assertThat(plan.hasStoreKeepingSideEffect()).isTrue();
    }

    @Test
    void shouldReportStoreKeepingMessagingWhenMessagingPairedWithStore() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST),
            EnumSet.of(OutputAdapterKind.MESSAGING, OutputAdapterKind.JPA));

        assertThat(plan.hasStoreKeepingMessaging()).isTrue();
        assertThat(plan.hasStoreFreeOutput()).isFalse();
        assertThat(plan.hasStoreKeepingSideEffect()).isTrue();
    }

    @Test
    void shouldNotReportStoreKeepingWhenStoreOnly() {

        assertThat(AdapterPlan.DEFAULT.hasStoreKeepingSideEffect()).isFalse();
        assertThat(AdapterPlan.DEFAULT.hasSideEffectOutput()).isFalse();
        assertThat(AdapterPlan.DEFAULT.hasStoreFreeOutput()).isFalse();
    }

    @Test
    void shouldReportCliInputAndCountAsAnInputWhenCliChosen() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective("dispatch", EnumSet.noneOf(CrudOperation.class)));

        assertThat(plan.hasCliInput()).as("cli input reported").isTrue();
        assertThat(plan.hasAnyInput()).as("cli counts as an input").isTrue();
        assertThat(plan.hasRestInput()).as("no rest input").isFalse();
        assertThat(plan.carriesCliOperation(CrudOperation.SAVE)).as("empty scope carries all").isTrue();
    }

    @Test
    void shouldNotCarryCliOperationWhenNoCliDirectivePresent() {

        assertThat(AdapterPlan.DEFAULT.hasCliInput()).as("no cli input").isFalse();
        assertThat(AdapterPlan.DEFAULT.carriesCliOperation(CrudOperation.SAVE)).as("no cli operation carried")
            .isFalse();
    }

    private static AdapterPlan aiPlan(final boolean withStore) {

        final Set<OutputAdapterKind> outputs = EnumSet.of(OutputAdapterKind.AI);

        if (withStore) {

            outputs.add(OutputAdapterKind.JPA);
        }
        final AiDirective directive
            = new AiDirective("summarizer", AiCapability.COMPLETION, "{body}", "", "result", false);
        return new AdapterPlan(EnumSet.of(InputAdapterKind.REST), outputs, EnumSet.noneOf(CrudOperation.class),
            BulkDeliverySemantic.ATOMIC, null, null, directive);
    }
}
