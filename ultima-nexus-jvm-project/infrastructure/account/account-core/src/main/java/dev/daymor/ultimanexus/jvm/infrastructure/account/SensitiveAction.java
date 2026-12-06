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

import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The proof a sensitive action asks for: the current password, or a sign-in recent enough.
 *
 * <p>
 * A password check counts towards the same backoff as a sign-in, so the action cannot be used to guess it. Without
 * a password the access token must carry an {@code auth_time} inside the step-up window, which a refresh never
 * advances.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Account> account = action.prove(accountId, claims, currentPasswordOrNull);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SensitiveAction {

    /** Finds the account. */
    private final AccountDirectory directory;

    /** Checks the password. */
    private final SignInService signIn;

    /** Checks the age of the sign-in. */
    private final StepUp stepUp;

    SensitiveAction(final AccountDirectory directory, final SignInService signIn, final StepUp stepUp) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.signIn = Objects.requireNonNull(signIn, "signIn");
        this.stepUp = Objects.requireNonNull(stepUp, "stepUp");
    }

    Mono<Account>
        prove(final UUID accountId, final Map<String, Object> claims, final @Nullable String currentPassword) {

        if (currentPassword != null) {

            return ReactorFlow.toMono(signIn.verifyPassword(accountId, currentPassword));
        }
        return ReactorFlow.toMono(stepUp.require(claims))
            .then(Lazily.mono(() -> directory.findById(accountId)))
            .switchIfEmpty(Mono.error(SignInRefusedException::new));
    }
}
