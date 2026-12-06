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

package dev.daymor.ultimanexus.kmp.frontend

import androidx.compose.runtime.Immutable

/**
 * Who is using the app, and the roles they hold.
 *
 * **This is a usability type, not a security control.** Hiding a button does not protect anything: a modified request
 * reaches the endpoint regardless, so the server authorises every call on its own and would refuse this one. What it
 * removes is a dead end — an action offered to someone who cannot perform it, which spends a round trip to answer "you
 * do not have access to this" for a thing the app already knew was refused.
 *
 * [empty] is the honest default for a screen with nobody signed in yet, and it grants nothing. A screen that wants to
 * offer an action to a signed-out viewer should say so with [unrestricted] rather than seeding a role it has not seen,
 * so that "we do not know" and "anyone may" stay distinguishable.
 *
 * Build one with [signedIn] for a signed-in session — the [subject] is what the server stamps as the owner of a row the
 * viewer creates, so the screens of an owned entity can tell the viewer's own rows from everyone else's — [of] for a
 * session whose subject the app does not know, [empty] for a signed-out one, or [unrestricted] for an app that
 * configures no security at all — where gating on roles nobody issues would hide every action from everybody.
 */
// Immutable rather than merely a data class: a Set component makes Compose treat the type as
// unstable, so every gated screen would recompose whenever its parent did. The constructor is
// private so that every route in copies the caller's collection, which is what makes the promise
// true rather than merely asserted -- an @Immutable a caller can violate breaks recomposition.
@Immutable
public class ViewerRoles
private constructor(
    /**
     * The name the server knows the viewer by, or `null` when nobody is signed in or the app did not say. For an owned
     * entity it is the owner the server stamps on the viewer's own rows.
     */
    public val subject: String?,
    private val held: Set<String>,
    private val unrestricted: Boolean,
) {

    /**
     * Whether [other] grants exactly the same actions.
     *
     * Value equality matters beyond tidiness: Compose skips a recomposition when a parameter compares equal, so a
     * screen handed a freshly built but identical instance on every frame would otherwise redraw forever.
     *
     * @param other the instance to compare with.
     * @return whether both are the same viewer holding the same roles.
     */
    override fun equals(other: Any?): Boolean {

        if (this === other) {
            return true
        }
        return other is ViewerRoles &&
            subject == other.subject &&
            held == other.held &&
            unrestricted == other.unrestricted
    }

    /**
     * The hash of the viewer and the roles held.
     *
     * @return the hash code.
     */
    override fun hashCode(): Int = 31 * (31 * subject.hashCode() + held.hashCode()) + unrestricted.hashCode()

    /**
     * A description for a log or a test failure.
     *
     * @return the rendered viewer and roles.
     */
    override fun toString(): String {

        if (unrestricted) {
            return "ViewerRoles(unrestricted)"
        }
        val roles = held.sorted().joinToString(", ")
        return if (subject == null) "ViewerRoles($roles)" else "ViewerRoles($subject: $roles)"
    }

    /**
     * Whether the viewer may take an action restricted to [required].
     *
     * An empty [required] means the action names no roles, which is a grant: an entity with no declared restriction is
     * open to anyone the server let this far. The check is a plain intersection — role hierarchies are the server's to
     * expand, and a client that tried to infer "ADMIN implies LISTENER" would disagree with it the moment the hierarchy
     * changed.
     *
     * @param required the roles the action is restricted to, empty when it is not restricted.
     * @return whether the action should be offered.
     */
    public fun canPerform(required: Set<String>): Boolean =
        unrestricted || required.isEmpty() || required.any { it in held }

    /**
     * Whether the viewer may write a shared row — one that has no owner.
     *
     * Unlike [canPerform], an empty [sharedRoles] is a refusal: an owned entity that names no shared-row writers lets
     * nobody write a shared row, so reading "no roles" as a grant here would offer every viewer an edit the server
     * answers with "not found".
     *
     * @param sharedRoles the roles the entity lets write a shared row.
     * @return whether a shared row's write actions should be offered.
     */
    public fun canWriteShared(sharedRoles: Set<String>): Boolean = unrestricted || sharedRoles.any { it in held }

    /**
     * Whether the viewer may write a row of an owned entity, given who owns it.
     *
     * The rule the server applies: a row the viewer owns is theirs to write, a shared row (no [owner]) is writable by
     * the [sharedRoles] alone, and anyone else's row is not writable at all — the server narrows writes to the caller's
     * own and shared rows, so offering an edit on another person's row ends in "not found". A viewer whose [subject] is
     * unknown owns nothing.
     *
     * @param owner the owner the row carries, `null` for a shared row.
     * @param sharedRoles the roles the entity lets write a shared row.
     * @return whether the row's write actions should be offered.
     */
    public fun canWriteOwned(owner: String?, sharedRoles: Set<String>): Boolean =
        when {
            unrestricted -> true
            owner == null -> canWriteShared(sharedRoles)
            else -> owner == subject
        }

    public companion object {

        /**
         * Nobody is signed in, so nothing restricted is offered.
         *
         * @return the empty set of roles.
         */
        public fun empty(): ViewerRoles = ViewerRoles(null, emptySet(), false)

        /**
         * Every check passes, for an app that declares no security.
         *
         * @return roles that grant every action.
         */
        public fun unrestricted(): ViewerRoles = ViewerRoles(null, emptySet(), true)

        /**
         * A signed-in session: who it is, and the roles it carries.
         *
         * @param subject the name the server knows the viewer by — the owner it stamps on the viewer's own rows.
         * @param roles the role names the server issued for this session.
         * @return the viewer.
         */
        public fun signedIn(subject: String, roles: Collection<String>): ViewerRoles =
            ViewerRoles(subject, roles.toSet(), false)

        /**
         * A signed-in session: who it is, and the roles it carries.
         *
         * @param subject the name the server knows the viewer by — the owner it stamps on the viewer's own rows.
         * @param roles the role names the server issued for this session.
         * @return the viewer.
         */
        public fun signedIn(subject: String, vararg roles: String): ViewerRoles =
            ViewerRoles(subject, roles.toSet(), false)

        /**
         * The roles of a session whose subject the app does not know.
         *
         * Enough for an app whose entities are not owned; on an owned entity such a viewer owns no row, so only shared
         * rows can offer it their write actions.
         *
         * @param roles the role names the server issued for this session.
         * @return the viewer's roles.
         */
        public fun of(roles: Collection<String>): ViewerRoles = ViewerRoles(null, roles.toSet(), false)

        /**
         * The roles of a session whose subject the app does not know.
         *
         * @param roles the role names the server issued for this session.
         * @return the viewer's roles.
         */
        public fun of(vararg roles: String): ViewerRoles = ViewerRoles(null, roles.toSet(), false)
    }
}
