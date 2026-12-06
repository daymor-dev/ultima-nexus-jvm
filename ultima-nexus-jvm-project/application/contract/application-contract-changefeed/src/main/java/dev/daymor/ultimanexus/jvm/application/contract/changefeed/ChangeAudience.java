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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import org.jspecify.annotations.Nullable;

/**
 * Who a committed change belongs to, so a feed can show it only to the
 * subscribers entitled to read the changed row.
 *
 * <p>
 * An entity declaring {@code @OwnedBy} narrows every REST read to the
 * caller's own rows; the change feed applies the same rule. The publisher
 * stamps each change with the row's owner and published flag, and a
 * subscription carrying an {@code OwnershipScope} (see
 * {@link ChangeFeedRequest#ownership()}) receives only the changes that
 * scope may read. A row whose owner cannot be determined is
 * {@link #unresolved() unresolved} and reaches no scoped subscriber: a feed
 * fails closed rather than delivering a snapshot it cannot attribute.
 * </p>
 *
 * {@snippet :
 *
 * ChangeAudience mine = ChangeAudience.owned("alice", false);
 *
 * ChangeAudience common = ChangeAudience.shared();
 * }
 *
 * @param  owner      the owner of the changed row, or {@code null} for a
 *                    shared row no subject owns.
 * @param  published  whether the owner published the row to other
 *                    subjects.
 * @param  attributed {@code false} when the row's owner could not be
 *                    read, so no scoped subscriber may receive it.
 * @param  party      the row's second subject ({@code alsoReadableBy}), or
 *                    {@code null} when the entity has none or it is unset.
 * @param  id         the identity of the row a read grant opens: the row's
 *                    own identifier, or its parent's for a row owned through
 *                    one; {@code null} when it could not be read.
 * @author            Malcolm Rozé
 * @see               ChangeFeedRequest
 * @since             0.9.0
 */
public record ChangeAudience(
    @Nullable String owner, boolean published, boolean attributed, @Nullable String party, @Nullable String id) {

    /** The audience of a row nobody owns, and of every entity that declares no owner. */
    private static final ChangeAudience SHARED = new ChangeAudience(null, false, true);

    /** The audience of a row whose owner could not be read. */
    private static final ChangeAudience UNRESOLVED = new ChangeAudience(null, false, false);

    /**
     * Creates an audience with neither a second subject nor a row identity, which only the owner and the
     * published flag can open.
     *
     * @param owner      the owner of the changed row, {@code null} for a shared row.
     * @param published  whether the owner published the row.
     * @param attributed {@code false} when the owner could not be read.
     */
    public ChangeAudience(final @Nullable String owner, final boolean published, final boolean attributed) {

        this(owner, published, attributed, null, null);
    }

    /**
     * This audience also naming the row's second subject and the identity a read grant opens.
     *
     * @param  secondSubject the second subject, {@code null} when none.
     * @param  rowId         the identifier a read grant is matched against.
     * @return               the audience.
     */
    public ChangeAudience withNamedSubjects(final @Nullable String secondSubject, final @Nullable String rowId) {

        return new ChangeAudience(owner, published, attributed, secondSubject, rowId);
    }

    /**
     * Returns the audience of a shared row.
     *
     * @return the shared audience.
     */
    public static ChangeAudience shared() {

        return SHARED;
    }

    /**
     * Returns the audience of a row some subject owns.
     *
     * @param  owner     the owner's identity, compared as text with the
     *                   subscriber's.
     * @param  published whether the owner published the row.
     * @return           the owned audience.
     */
    public static ChangeAudience owned(final String owner, final boolean published) {

        return new ChangeAudience(owner, published, true);
    }

    /**
     * Returns the audience of a row whose owner could not be read.
     *
     * @return the audience no scoped subscriber belongs to.
     */
    public static ChangeAudience unresolved() {

        return UNRESOLVED;
    }
}
