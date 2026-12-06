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

import java.util.concurrent.Flow;

/**
 * The non-blocking peer of {@link LinkGuard}, consulted by the generated
 * reactive link services.
 *
 * <p>
 * The returned publisher completes empty to let the link proceed, or signals an
 * error to refuse it — {@code DomainInvariantException} answers
 * {@code 422 Unprocessable Content}. It is subscribed inside the link's
 * transaction, on the same reactive chain as the write. Several guards run one
 * after the other in their {@code @Order}; the first error wins.
 * </p>
 *
 * {@snippet :
 * @Component
 * class TrackTagGuard implements ReactiveLinkGuard<TrackTagId> {
 *
 *     @Override
 *     public Flow.Publisher<Void> check(final LinkAttempt<TrackTagId> attempt) {
 *
 *         return switch (attempt) {
 *
 *             case LinkAttempt.Link(TrackTagId key) -> ReactorFlow.toFlow(refuseIfShadowed(key));
 *             case LinkAttempt.Unlink<TrackTagId> _ -> ReactorFlow.toFlow(Mono.empty());
 *         };
 *     }
 * }
 * }
 *
 * @param  <K> the join key type of the guarded relationship.
 * @author     Malcolm Rozé
 * @see        LinkAttempt
 * @see        LinkGuard
 * @since      0.9.0
 */
@FunctionalInterface
public interface ReactiveLinkGuard<K> {

    /**
     * Returns a publisher that completes empty to allow the attempt, or errors to
     * refuse it.
     *
     * @param  attempt the link or unlink about to be performed.
     * @return         the decision, as a publisher of no values.
     */
    Flow.Publisher<Void> check(LinkAttempt<K> attempt);
}
