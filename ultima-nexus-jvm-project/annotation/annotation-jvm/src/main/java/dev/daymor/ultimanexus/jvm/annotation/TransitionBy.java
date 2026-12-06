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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * Which party of a two-party {@link OwnedBy owned} entity may drive a
 * {@link Transition}.
 *
 * <p>
 * An entity that names a second subject with {@link OwnedBy#alsoReadableBy()}
 * has two parties: the owner and the second subject. Lifecycle events are where
 * the two differ — the inviter of a share revokes it, the invitee accepts or
 * declines it, and neither may do the other's move. The restriction is applied
 * to the row the transition loads, in the same query that narrows every owned
 * read, so a caller outside the party gets "not found" exactly as for a row they
 * cannot see, and no guard method has to learn who is calling.
 * </p>
 *
 * {@snippet :
 * @Transition(from = "INVITED", on = "accept", to = "ACCEPTED", by = TransitionBy.PARTY)
 * @Transition(from = "ACCEPTED", on = "revoke", to = "REVOKED", by = TransitionBy.OWNER)
 * public record PlaylistShare(...) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Transition#by()
 * @see    OwnedBy#alsoReadableBy()
 * @since  0.9.0
 */
public enum TransitionBy {

    /** The owner, and the second subject when the entity names one. The default. */
    EITHER,

    /** Only the owner. The second subject can read the row but not move it. */
    OWNER,

    /** Only the second subject named by {@link OwnedBy#alsoReadableBy()}. The owner cannot move it. */
    PARTY
}
