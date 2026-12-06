/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.Objects;

import lombok.AccessLevel;
import lombok.Getter;

/**
 * The services that prove an owner is present and end their sessions: the password check, the age of the sign-in
 * and the families of refresh tokens.
 *
 * {@snippet :
 *
 * Proof proof = new Proof(families, signIn, stepUp);
 * }
 *
 * @author Malcolm Rozé
 * @see    PasswordChanges
 * @since  0.9.0
 */
public final class Proof {

    /** Ends the sessions and opens the fresh one. */
    @Getter(AccessLevel.PACKAGE)
    private final RefreshFamilies families;

    /** Checks the current password. */
    @Getter(AccessLevel.PACKAGE)
    private final SignInService signIn;

    /** Checks the age of the sign-in. */
    @Getter(AccessLevel.PACKAGE)
    private final StepUp stepUp;

    /**
     * Groups the services.
     *
     * @param families ends the sessions and opens the fresh one.
     * @param signIn   checks the current password.
     * @param stepUp   checks the age of the sign-in.
     */
    public Proof(final RefreshFamilies families, final SignInService signIn, final StepUp stepUp) {

        this.families = Objects.requireNonNull(families, "families");
        this.signIn = Objects.requireNonNull(signIn, "signIn");
        this.stepUp = Objects.requireNonNull(stepUp, "stepUp");
    }
}
