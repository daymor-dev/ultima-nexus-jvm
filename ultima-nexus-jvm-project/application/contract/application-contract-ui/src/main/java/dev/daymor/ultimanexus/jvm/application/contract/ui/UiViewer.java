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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

/**
 * Who is looking at a rendered screen, and the roles they hold.
 *
 * <p>
 * <strong>This is a usability type, not a security control.</strong> Hiding a
 * button protects nothing: a crafted request reaches the endpoint regardless, and
 * the server authorises every call on its own. What it removes is a dead end — an
 * Edit offered on a row whose only outcome is "not found".
 * </p>
 *
 * <p>
 * The rules are the ones the server applies, stated for the screen: a row the
 * viewer owns is theirs to write, a shared row (no owner) is writable by the
 * entity's shared roles alone, and anybody else's row is not writable at all. The
 * multiplatform screens answer the same questions with the same rules, so every
 * renderer offers exactly the same actions on the same row.
 * </p>
 *
 * <p>
 * {@link #anonymous()} grants nothing and is the honest answer when nobody is
 * signed in or nothing can tell who is. {@link #unrestricted()} is for an
 * application that configures no security at all, where gating on roles nobody
 * issues would hide every action from everybody — so "we do not know" and "anyone
 * may" stay distinguishable.
 * </p>
 *
 * {@snippet :
 *
 * UiViewer viewer = UiViewer.signedIn("alice", Set.of("USER"));
 *
 * boolean mine = viewer.canWriteOwned("alice", Set.of("ADMIN"));   // true
 *
 * boolean shared = viewer.canWriteOwned(null, Set.of("ADMIN"));    // false
 *
 * boolean theirs = viewer.canWriteOwned("bob", Set.of("ADMIN"));   // false
 * }
 *
 * @param  subject          the name the server knows the viewer by — the owner it
 *                          stamps on the viewer's own rows — or {@code null} when
 *                          nobody is signed in or it is not known.
 * @param  roles            the role names the session carries, in a stable order.
 * @param  grantsEverything whether every check passes, for an application that
 *                          declares no security.
 * @author                  Malcolm Rozé
 * @see                     UiViewerSource
 * @see                     UiOwnership
 * @since                   0.9.0
 */
public record UiViewer(@Nullable String subject, Set<String> roles, boolean grantsEverything) implements Serializable {

    /** Serialization version. */
    @Serial
    private static final long serialVersionUID = 1L;

    /** The viewer nobody is signed in as. */
    private static final UiViewer NOBODY = new UiViewer(null, Set.of(), false);

    /** The viewer of an application declaring no security. */
    private static final UiViewer EVERY_ACTION = new UiViewer(null, Set.of(), true);

    /**
     * Canonical constructor copying the roles into a stable, immutable order.
     *
     * @param subject          the name the server knows the viewer by, or {@code null}.
     * @param roles            the role names the session carries.
     * @param grantsEverything whether every check passes.
     */
    public UiViewer {

        roles = Collections.unmodifiableSet(new TreeSet<>(roles));
    }

    /**
     * Nobody is signed in, so nothing restricted is offered.
     *
     * {@snippet :
     *
     * UiViewer viewer = UiViewer.anonymous();
     * }
     *
     * @return the viewer holding no subject and no role.
     */
    public static UiViewer anonymous() {

        return NOBODY;
    }

    /**
     * Every check passes, for an application that declares no security.
     *
     * {@snippet :
     *
     * UiViewer viewer = UiViewer.unrestricted();
     * }
     *
     * @return the viewer every action is offered to.
     */
    public static UiViewer unrestricted() {

        return EVERY_ACTION;
    }

    /**
     * A signed-in session: who it is, and the roles it carries.
     *
     * {@snippet :
     *
     * UiViewer viewer = UiViewer.signedIn(principal.name(), principal.roles());
     * }
     *
     * @param  subject the name the server knows the viewer by — the owner it stamps
     *                 on the viewer's own rows.
     * @param  roles   the role names the server issued for this session.
     * @return         the viewer.
     */
    public static UiViewer signedIn(final String subject, final Collection<String> roles) {

        Objects.requireNonNull(subject, "subject");

        return new UiViewer(subject, Set.copyOf(roles), false);
    }

    /**
     * The roles of a session whose subject is not known.
     *
     * <p>
     * Enough for an entity that is not owned; on an owned entity such a viewer
     * owns no row, so only shared rows can offer it their write actions.
     * </p>
     *
     * {@snippet :
     *
     * UiViewer viewer = UiViewer.of(Set.of("ADMIN"));
     * }
     *
     * @param  roles the role names the server issued for this session.
     * @return       the viewer.
     */
    public static UiViewer of(final Collection<String> roles) {

        return new UiViewer(null, Set.copyOf(roles), false);
    }

    /**
     * Whether the viewer may take an action restricted to {@code required}.
     *
     * <p>
     * An empty {@code required} names no roles, which is a grant: an entity with no
     * declared restriction is open to anyone the server let this far. The check is
     * a plain intersection — role hierarchies are the server's to expand.
     * </p>
     *
     * {@snippet :
     *
     * boolean offered = viewer.canPerform(Set.of("ADMIN"));
     * }
     *
     * @param  required the roles the action is restricted to, empty when it is not.
     * @return          whether the action should be offered.
     */
    public boolean canPerform(final Collection<String> required) {

        return grantsEverything || required.isEmpty() || holdsAny(required);
    }

    /**
     * Whether the viewer may write a shared row — one that has no owner.
     *
     * <p>
     * Unlike {@link #canPerform(Collection)}, an empty {@code sharedRoles} is a
     * refusal: an owned entity naming no shared-row writers lets nobody write a
     * shared row.
     * </p>
     *
     * {@snippet :
     *
     * boolean curates = viewer.canWriteShared(Set.of("ADMIN"));
     * }
     *
     * @param  sharedRoles the roles the entity lets write a shared row.
     * @return             whether a shared row's write actions should be offered.
     */
    public boolean canWriteShared(final Collection<String> sharedRoles) {

        return grantsEverything || holdsAny(sharedRoles);
    }

    /**
     * Whether the viewer may write a row of an owned entity, given who owns it.
     *
     * <p>
     * A row the viewer owns is theirs to write, a shared row ({@code owner}
     * {@code null}) is writable by the shared roles alone, and anyone else's row is
     * not writable at all. A viewer whose subject is unknown owns nothing.
     * </p>
     *
     * {@snippet :
     *
     * boolean offered = viewer.canWriteOwned(note.owner(), Set.of("ADMIN"));
     * }
     *
     * @param  owner       the owner the row carries, {@code null} for a shared row.
     * @param  sharedRoles the roles the entity lets write a shared row.
     * @return             whether the row's write actions should be offered.
     */
    public boolean canWriteOwned(final @Nullable String owner, final Collection<String> sharedRoles) {

        if (owner == null) {

            return canWriteShared(sharedRoles);
        }
        return grantsEverything || owner.equals(subject);
    }

    private boolean holdsAny(final Collection<String> candidates) {

        return candidates.stream().anyMatch(roles::contains);
    }
}
