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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.Flow;

/**
 * Records when each sign-in last proved who the person is, the {@code auth_time} of its tokens.
 *
 * <p>
 * A sign-in is identified by the family of the refresh tokens it issued. A refresh never advances the time; only a
 * password check does ({@link #markAuthenticated}).
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Instant> authTime = sessions.authenticatedAt(familyId);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface SignInSessions {

    /**
     * Records a new sign-in.
     *
     * @param  familyId  the family of its refresh tokens, also the sign-in's identifier.
     * @param  accountId the account.
     * @param  at        when the person proved who they are.
     * @return           a publisher completing once the sign-in is stored.
     */
    Flow.Publisher<Void> begin(UUID familyId, UUID accountId, Instant at);

    /**
     * Reads when a sign-in last authenticated.
     *
     * @param  familyId the family.
     * @return          a publisher emitting the instant, or completing empty for a family with no record.
     */
    Flow.Publisher<Instant> authenticatedAt(UUID familyId);

    /**
     * Records that the person proved who they are again within the sign-in.
     *
     * <p>
     * Conditional on the sign-in belonging to the account, so a session identifier taken from elsewhere cannot
     * advance another account's time.
     * </p>
     *
     * @param  familyId  the family.
     * @param  accountId the account the sign-in must belong to.
     * @param  at        when.
     * @return           a publisher emitting {@code true} when the time was stored and {@code false} when the
     *                   account has no such sign-in.
     */
    Flow.Publisher<Boolean> markAuthenticated(UUID familyId, UUID accountId, Instant at);

    /**
     * Deletes every sign-in record of an account, for the deletion of the account.
     *
     * @param  accountId the account.
     * @return           a publisher completing once they are deleted.
     */
    Flow.Publisher<Void> deleteAllOf(UUID accountId);
}
