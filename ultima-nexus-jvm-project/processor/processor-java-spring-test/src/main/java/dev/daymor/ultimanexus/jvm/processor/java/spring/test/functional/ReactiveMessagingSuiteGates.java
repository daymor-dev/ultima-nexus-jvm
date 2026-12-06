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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ReactiveMessagingCarriage;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;

/**
 * The predicates deciding which reactive restore, patch and bulk {@code FTReactiveMessaging*} suites a reactive
 * message-driven
 * entity carries - the reactive peers of the patch and bulk gates of {@link MessagingSuiteGates}, which also supplies
 * the table gate they start from.
 *
 * <p>
 * A suite applies exactly when the generator emitted the function it drives: each gate asks
 * {@link ReactiveMessagingCarriage}, the single definition the generator shares, so no suite is emitted for a function
 * that does not exist and no function goes unproven. The patch and bulk update suites additionally need a text column
 * to change, because a reactive function swallows a refused message and the command can only be proven by its effect.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    MessagingSuiteGates
 * @see    ReactiveMessagingCarriage
 * @since  0.9.0
 */
final class ReactiveMessagingSuiteGates {

    private ReactiveMessagingSuiteGates() {

        // Not instantiable
    }

    /**
     * Returns whether the reactive restore suite applies - the generator carries the restore function of a
     * soft-deleting, restorable entity and a suite can seed a row, delete it and assert over the table.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the reactive restore suite applies
     */
    static boolean restoreCarried(final EntityMetadata metadata) {

        return MessagingSuiteGates.reactiveAssertableOverTable(metadata)
            && ReactiveMessagingCarriage.carriesRestore(metadata);
    }

    /**
     * Returns whether the reactive merge-patch suite applies - the generator carries the patch function, a suite can
     * seed a row, and the entity has a text column whose change proves the patch ran.
     *
     * @param  metadata the entity metadata
     * @return          {@code true} when the reactive patch suite applies
     */
    static boolean patchCarried(final EntityMetadata metadata) {

        return MessagingSuiteGates.reactiveAssertableOverTable(metadata)
            && ReactiveMessagingCarriage.carriesPatch(metadata)
            && ReactiveMessagingMutation.of(metadata).isPresent();
    }

    /**
     * Returns whether the reactive bulk save-all and delete-all suite applies - the generator carries both functions
     * and a suite can assert over the table.
     *
     * @param  metadata the entity metadata
     * @param  bulk     the resolved {@code @Bulk} block
     * @return          {@code true} when the reactive bulk suite applies
     */
    static boolean bulkCarried(final EntityMetadata metadata, final BulkConfig bulk) {

        return MessagingSuiteGates.reactiveAssertableOverTable(metadata)
            && ReactiveMessagingCarriage.carriesSaveAll(metadata, bulk)
            && ReactiveMessagingCarriage.carriesDeleteAll(metadata, bulk);
    }

    /**
     * Returns whether the reactive bulk update-all suite applies - the generator carries the function, a suite can
     * seed a row, and the entity has a text column whose change proves the batch ran.
     *
     * @param  metadata the entity metadata
     * @param  bulk     the resolved {@code @Bulk} block
     * @return          {@code true} when the reactive bulk update suite applies
     */
    static boolean bulkUpdateCarried(final EntityMetadata metadata, final BulkConfig bulk) {

        return MessagingSuiteGates.reactiveAssertableOverTable(metadata)
            && ReactiveMessagingCarriage.carriesUpdateAll(metadata, bulk)
            && ReactiveMessagingMutation.of(metadata).isPresent();
    }
}
