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

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Flow;

/**
 * Keeps the links between a provider's subject and a local account.
 *
 * <p>
 * The key is the provider and the provider's subject, never an address: an address can be re-assigned, a
 * subject cannot.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<UUID> account = links.findAccount("google:1234");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface FederatedLinks {

    /**
     * Finds the account a federated identity is linked to.
     *
     * @param  key the identity's key (provider and subject).
     * @return     a publisher emitting the account's identifier, or completing empty when the identity is not
     *             linked.
     */
    Flow.Publisher<UUID> findAccount(String key);

    /**
     * Links an identity to an account.
     *
     * @param  accountId the account.
     * @param  provider  the provider's name.
     * @param  key       the identity's key.
     * @return           a publisher emitting {@code true} when the link was made and {@code false} when the key
     *                   was already linked, to this or another account.
     */
    Flow.Publisher<Boolean> link(UUID accountId, String provider, String key);

    /**
     * Lists the providers linked to an account.
     *
     * @param  accountId the account.
     * @return           a publisher emitting the provider names once, as a list.
     */
    Flow.Publisher<List<String>> providersOf(UUID accountId);

    /**
     * Lists the identities linked to an account with the provider, key and date of each.
     *
     * @param  accountId the account.
     * @return           a publisher emitting the providers once, as a list ordered by date, then key.
     */
    Flow.Publisher<List<LinkedProvider>> detailsOf(UUID accountId);

    /**
     * Removes a provider from an account, in one atomic step, only while the account keeps another way to sign in.
     *
     * <p>
     * Another way is a password, or a link to a different provider. Two removals racing for the last two providers
     * of an account without a password cannot both succeed. An implementation that keeps the links elsewhere has to
     * keep that guarantee.
     * </p>
     *
     * @param  accountId the account.
     * @param  provider  the provider's name.
     * @return           a publisher emitting {@code true} when the links to the provider were removed and
     *                   {@code false} when nothing was: the account has none there, or it would be left without a way
     *                   to sign in.
     */
    Flow.Publisher<Boolean> unlink(UUID accountId, String provider);

    /**
     * Deletes every link of an account, for the deletion of the account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once they are deleted.
     */
    Flow.Publisher<Void> deleteAllOf(UUID accountId);
}
