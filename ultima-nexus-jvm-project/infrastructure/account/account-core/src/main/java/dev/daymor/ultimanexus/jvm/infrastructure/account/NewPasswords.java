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

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;

/**
 * Judges a new password against the policy and hashes it off the event loop.
 *
 * <p>
 * Every flow that sets a password goes through here, so none can skip the policy or hash on a request thread.
 * </p>
 *
 * {@snippet :
 *
 * Mono<String> hash = passwords.accept(submitted, List.of(username, email));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class NewPasswords {

    /** The policy. */
    private final PasswordPolicy policy;

    /** The hashing. */
    private final PasswordHashing hashing;

    NewPasswords(final PasswordPolicy policy, final PasswordHashing hashing) {

        this.policy = Objects.requireNonNull(policy, "policy");
        this.hashing = Objects.requireNonNull(hashing, "hashing");
    }

    List<String> reasons(final String password, final Collection<String> context) {

        return policy.violations(password, context).stream().map(PasswordPolicy.Violation::message).toList();
    }

    Mono<String> hash(final String password) {

        return Mono.fromCallable(() -> hashing.encode(password)).subscribeOn(Schedulers.boundedElastic());
    }

    Mono<String> accept(final String password, final Collection<String> context) {

        final List<String> reasons = reasons(password, context);

        if (!reasons.isEmpty()) {

            return Mono.error(new InvalidAccountRequestException(reasons));
        }
        return hash(password);
    }
}
