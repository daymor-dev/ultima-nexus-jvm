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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Makes a child entity inherit the ownership and visibility of the parent it
 * belongs to.
 *
 * <p>
 * A child row, such as a playlist's entry, has no owner of its own: whose it is
 * follows from the parent it hangs off. Declaring {@link OwnedBy} on the child
 * would need a second owner column that can drift from the parent's. Naming the
 * to-one relationship instead makes the parent the single source of truth, and
 * every generated read and write of the child is decided by the parent's own
 * {@link OwnedBy} declaration:
 * </p>
 * <ul>
 * <li>a child is <em>readable</em> exactly when its parent is readable — the
 * parent's owner, its shared rows and, when the parent publishes rows, the
 * published ones;</li>
 * <li>a child is <em>writable</em> exactly when its parent is writable — the
 * parent's owner only, plus the shared rows for the parent's shared
 * roles;</li>
 * <li>a create, replacement or patch that points the child at a parent the
 * caller may not write is refused with {@code 404}, the answer an absent parent
 * gives, so the refusal confirms nothing;</li>
 * <li>a lookup, a page, a count, an aggregate, a filter and every bulk write
 * only reach children of readable (respectively writable) parents;</li>
 * <li>erasing an owner's data erases the children of the owner's parents.</li>
 * </ul>
 *
 * <p>
 * Without it, a child reached only by its own identifier is exposed to every
 * caller the role matrix admits: knowing a parent's id is enough to list, add
 * to and delete its children (broken object level authorization, OWASP API
 * Security Top 10, API1).
 * </p>
 *
 * <p>
 * The named property must be a to-one relationship whose target declares
 * {@link OwnedBy}. An entity declares either this or {@link OwnedBy}, never
 * both, and ownership does not chain: the target must be owned directly.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Secured(readRoles = "LISTENER", writeRoles = "LISTENER")
 * @OwnedBy(value = "owner", sharedReadable = false, publishedProperty = "shared")
 * public record Playlist(@Nullable UUID id, String name, @Nullable String owner, @Nullable Boolean shared) {}
 *
 * @GenerateStack
 * @Secured(readRoles = "LISTENER", writeRoles = "LISTENER")
 * @OwnedThrough("playlist")
 * public record PlaylistEntry(
 *     @Nullable UUID id, int position, @Relationship(type = RelationshipType.MANY_TO_ONE) Playlist playlist) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnedBy
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface OwnedThrough {

    /**
     * The to-one relationship property pointing at the owned parent.
     *
     * @return the name of the property holding the parent
     */
    String value();
}
