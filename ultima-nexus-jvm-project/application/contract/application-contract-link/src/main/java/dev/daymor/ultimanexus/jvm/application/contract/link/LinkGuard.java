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

package dev.daymor.ultimanexus.jvm.application.contract.link;

/**
 * A rule a many-to-many link must satisfy that no declarative constraint can
 * express — typically one that reads the other links or the rows at either end.
 *
 * <p>
 * Declare it as a bean typed with the relationship's join key, and every
 * generated blocking link service for that relationship consults it inside the
 * link's transaction, whichever transport the link came from. Throw to refuse;
 * throwing {@code DomainInvariantException} answers
 * {@code 422 Unprocessable Content}. Several guards run in their {@code @Order};
 * the first refusal wins. The reactive stack consults {@link ReactiveLinkGuard}.
 * </p>
 *
 * {@snippet :
 * @Component
 * class TrackTagGuard implements LinkGuard<TrackTagId> {
 *
 *     @Override
 *     public void check(final LinkAttempt<TrackTagId> attempt) {
 *
 *         if (attempt instanceof LinkAttempt.Link(TrackTagId key) && shadowed(key)) {
 *
 *             throw new DomainInvariantException("The track already carries a shared tag with that name");
 *         }
 *     }
 * }
 * }
 *
 * @param  <K> the join key type of the guarded relationship.
 * @author     Malcolm Rozé
 * @see        LinkAttempt
 * @since      0.9.0
 */
@FunctionalInterface
public interface LinkGuard<K> {

    /**
     * Refuses the attempt by throwing, or returns to let it proceed.
     *
     * @param attempt the link or unlink about to be performed.
     */
    void check(LinkAttempt<K> attempt);
}
