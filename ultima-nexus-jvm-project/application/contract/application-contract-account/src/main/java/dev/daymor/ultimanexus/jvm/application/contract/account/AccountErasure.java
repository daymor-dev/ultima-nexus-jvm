/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.util.UUID;
import java.util.concurrent.Flow;

/**
 * Erases what an application holds about an account when the account is deleted.
 *
 * <p>
 * The module removes its own tables itself. This hook removes the rows the application owns: an application that
 * marks its rows with the framework's ownership and personal-data annotations bridges it to the framework's owner
 * erasure, so the next owned entity is erased with no change here. It runs inside the deletion's transaction, after
 * the {@link AccountDeletionListener guards} agreed and before the account row is removed, so a failure rolls the
 * whole deletion back and it can simply be tried again.
 * </p>
 *
 * {@snippet :
 *
 * AccountErasure erasure = accountId -> reactiveOwnedDataErasure.eraseAll(accountId.toString());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface AccountErasure {

    /**
     * Erases the application's data about an account.
     *
     * @param  accountId the account being deleted.
     * @return           a publisher completing once the data is erased.
     */
    Flow.Publisher<Void> erase(UUID accountId);
}
