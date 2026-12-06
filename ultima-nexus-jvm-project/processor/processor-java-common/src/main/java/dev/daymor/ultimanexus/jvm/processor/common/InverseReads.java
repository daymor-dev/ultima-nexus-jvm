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

package dev.daymor.ultimanexus.jvm.processor.common;

import org.jspecify.annotations.Nullable;

/**
 * The reads the other side of a relationship declared for this one.
 *
 * <p>
 * A read declared on the inverse side — {@code FIND} on {@code Album.tracks},
 * mapped by {@code Track.album} — can only be served by the side that holds
 * the key: the rows are the owner's, correlated by a column on its own table or
 * on the join table it owns. So the owner generates the endpoint, and needs to
 * know what the inverse asked for. That declaration lives on another type,
 * which is why it is resolved when the owner's relationship is read rather than
 * when the inverse's is.
 * </p>
 *
 * {@snippet :
 *
 * InverseReads reads = relationship.inverseReads();
 *
 * if (reads.find()) {
 *
 *     // emit GET /albums/{albumId}/tracks from Track's own stack
 * }
 * }
 *
 * @param  fieldName the inverse side's field, the path segment its reads are
 *                   served under, or empty when the inverse declared none.
 * @param  find      whether the inverse declared {@code FIND}.
 * @param  count     whether the inverse declared {@code COUNT}.
 * @param  creation  what the inverse declared with {@code CREATE_WITH_CHILDREN}, or
 *                   {@code null} when it did not.
 * @param  orderBy   the owner's property the inverse declared as the order of its
 *                   children, or empty when it declared none.
 * @param  editing   what the inverse declared with {@code CHILDREN_EDITOR}, or
 *                   {@code null} when it did not.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record InverseReads(
    String fieldName, boolean find, boolean count, @Nullable ChildrenCreation creation, String orderBy,
    @Nullable ChildrenEditing editing) {

    /** No read declared on the inverse side, or no inverse side at all. */
    public static final InverseReads NONE = new InverseReads("", false, false);

    /**
     * Creates the reads of an inverse side that asked for no creation with its
     * children.
     *
     * @param fieldName the inverse side's field.
     * @param find      whether the inverse declared {@code FIND}.
     * @param count     whether the inverse declared {@code COUNT}.
     */
    public InverseReads(final String fieldName, final boolean find, final boolean count) {

        this(fieldName, find, count, null);
    }

    /**
     * Creates the reads of an inverse side that declared no order for its
     * children.
     *
     * @param fieldName the inverse side's field.
     * @param find      whether the inverse declared {@code FIND}.
     * @param count     whether the inverse declared {@code COUNT}.
     * @param creation  what the inverse declared with {@code CREATE_WITH_CHILDREN}, or
     *                  {@code null}.
     */
    public InverseReads(
        final String fieldName, final boolean find, final boolean count, final @Nullable ChildrenCreation creation) {

        this(fieldName, find, count, creation, "");
    }

    /**
     * Creates the reads of an inverse side that asked for its children to be edited
     * in place by no one.
     *
     * @param fieldName the inverse side's field.
     * @param find      whether the inverse declared {@code FIND}.
     * @param count     whether the inverse declared {@code COUNT}.
     * @param creation  what the inverse declared with {@code CREATE_WITH_CHILDREN}, or
     *                  {@code null}.
     * @param orderBy   the property the inverse declared as the order of its children,
     *                  or empty.
     */
    public InverseReads(
        final String fieldName, final boolean find, final boolean count, final @Nullable ChildrenCreation creation,
        final String orderBy) {

        this(fieldName, find, count, creation, orderBy, null);
    }

    /**
     * Returns whether the inverse side declared an order for its children.
     *
     * @return whether the children are an ordered list.
     */
    public boolean ordered() {

        return !orderBy.isEmpty();
    }

    /**
     * Returns whether the inverse side declared any read to serve.
     *
     * @return whether an endpoint is owed to the inverse side.
     */
    public boolean declared() {

        return find || count;
    }
}
