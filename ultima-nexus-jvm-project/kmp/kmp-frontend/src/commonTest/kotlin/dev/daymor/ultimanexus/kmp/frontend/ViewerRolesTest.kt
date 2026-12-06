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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Tests for [ViewerRoles].
 *
 * **These exist because of a shipped defect.** An entity declaring `@Secured(readRoles = "LISTENER", writeRoles =
 * "ADMIN")` had the rule enforced by the server, which answered 403, while the generated screen offered the create
 * action to everybody — so a newly registered account was shown a button whose only possible outcome was a refusal. The
 * declaration reached one surface and not the other.
 *
 * The two directions are both pinned here, because a gate is as wrong when it hides an action from someone entitled to
 * it as when it offers one that cannot succeed.
 */
class ViewerRolesTest {

    @Test
    fun anActionRestrictedToAHeldRoleIsOffered() {
        val viewer = ViewerRoles.of(ADMIN, LISTENER)

        assertTrue(viewer.canPerform(setOf(ADMIN)))
    }

    @Test
    fun anActionRestrictedToARoleTheViewerLacksIsWithheld() {
        val viewer = ViewerRoles.of(LISTENER)

        assertFalse(viewer.canPerform(setOf(ADMIN)))
    }

    @Test
    fun anyOneOfTheRequiredRolesIsEnough() {
        val viewer = ViewerRoles.of(LISTENER)

        assertTrue(viewer.canPerform(setOf(ADMIN, LISTENER)))
    }

    /** An entity with no declared restriction is open to whoever the server admitted. */
    @Test
    fun anUnrestrictedActionIsOfferedEvenToAViewerHoldingNothing() {
        assertTrue(ViewerRoles.empty().canPerform(emptySet()))
    }

    @Test
    fun aSignedOutViewerIsOfferedNothingRestricted() {
        assertFalse(ViewerRoles.empty().canPerform(setOf(LISTENER)))
    }

    /**
     * An app with no security configured issues no roles. Gating on them would hide every restricted action from
     * everyone, which is worse than the defect being fixed.
     */
    @Test
    fun anAppWithoutSecurityOffersEveryAction() {
        assertTrue(ViewerRoles.unrestricted().canPerform(setOf(ADMIN)))
    }

    /**
     * Hierarchies are the server's to expand. A client inferring that ADMIN implies LISTENER would disagree with the
     * server the moment the hierarchy changed, and the disagreement would show up as an action that is offered and then
     * refused.
     */
    @Test
    fun aRoleHierarchyIsNotInferred() {
        val admin = ViewerRoles.of(ADMIN)

        assertFalse(admin.canPerform(setOf(LISTENER)))
    }

    /**
     * Compose skips a recomposition only when a parameter compares equal. A screen handed a freshly built but identical
     * instance each frame would otherwise redraw forever, which is why value equality is pinned rather than left to the
     * default identity comparison.
     */
    @Test
    fun twoViewersHoldingTheSameRolesAreEqual() {
        assertEquals(ViewerRoles.of(ADMIN, LISTENER), ViewerRoles.of(LISTENER, ADMIN))
        assertEquals(ViewerRoles.of(ADMIN).hashCode(), ViewerRoles.of(ADMIN).hashCode())
    }

    @Test
    fun viewersHoldingDifferentRolesAreNotEqual() {
        assertNotEquals(ViewerRoles.of(ADMIN), ViewerRoles.of(LISTENER))
    }

    /** Holding nothing and being exempt from every check grant different things. */
    @Test
    fun anEmptyViewerIsNotAnUnrestrictedOne() {
        assertNotEquals(ViewerRoles.empty(), ViewerRoles.unrestricted())
    }

    /**
     * The owned-row rule, pinned because the screens once offered Edit and Delete on a shared row to a viewer who could
     * not write it: the server narrows writes to the caller's own rows and the shared rows its shared roles cover, so
     * everything else ends in "not found".
     */
    @Test
    fun aViewersOwnRowIsWritable() {
        val viewer = ViewerRoles.signedIn(ALICE, LISTENER)

        assertTrue(viewer.canWriteOwned(ALICE, setOf(ADMIN)))
    }

    @Test
    fun anotherViewersRowIsNotWritableEvenWithTheSharedRole() {
        val viewer = ViewerRoles.signedIn(ALICE, ADMIN)

        assertFalse(viewer.canWriteOwned(BOB, setOf(ADMIN)))
    }

    @Test
    fun aSharedRowIsWritableByASharedRoleHolder() {
        val viewer = ViewerRoles.signedIn(ALICE, ADMIN)

        assertTrue(viewer.canWriteOwned(null, setOf(ADMIN)))
    }

    @Test
    fun aSharedRowIsNotWritableWithoutASharedRole() {
        val viewer = ViewerRoles.signedIn(ALICE, LISTENER)

        assertFalse(viewer.canWriteOwned(null, setOf(ADMIN)))
    }

    /** No declared shared-row writer means nobody writes a shared row — not "anyone may". */
    @Test
    fun aSharedRowIsNotWritableWhenTheEntityNamesNoSharedRole() {
        val viewer = ViewerRoles.signedIn(ALICE, ADMIN)

        assertFalse(viewer.canWriteShared(emptySet()))
        assertFalse(viewer.canWriteOwned(null, emptySet()))
    }

    @Test
    fun aViewerWithoutASubjectOwnsNoRow() {
        val viewer = ViewerRoles.of(LISTENER)

        assertFalse(viewer.canWriteOwned(ALICE, setOf(ADMIN)))
    }

    @Test
    fun anAppWithoutSecurityOffersEveryOwnedRowWrite() {
        val viewer = ViewerRoles.unrestricted()

        assertTrue(viewer.canWriteOwned(BOB, setOf(ADMIN)))
        assertTrue(viewer.canWriteOwned(null, emptySet()))
    }

    @Test
    fun theSubjectIsWhatTheSessionNamed() {
        assertEquals(ALICE, ViewerRoles.signedIn(ALICE, listOf(LISTENER)).subject)
    }

    @Test
    fun viewersWithTheSameRolesButDifferentSubjectsAreNotEqual() {
        assertNotEquals(ViewerRoles.signedIn(ALICE, LISTENER), ViewerRoles.signedIn(BOB, LISTENER))
        assertNotEquals(ViewerRoles.signedIn(ALICE, LISTENER), ViewerRoles.of(LISTENER))
    }

    @Test
    fun theSameSignedInViewerIsEqual() {
        assertEquals(ViewerRoles.signedIn(ALICE, ADMIN, LISTENER), ViewerRoles.signedIn(ALICE, LISTENER, ADMIN))
        assertEquals(ViewerRoles.signedIn(ALICE, ADMIN).hashCode(), ViewerRoles.signedIn(ALICE, ADMIN).hashCode())
    }

    private companion object {

        const val ALICE = "alice"

        const val BOB = "bob"

        const val ADMIN = "ADMIN"

        const val LISTENER = "LISTENER"
    }
}
