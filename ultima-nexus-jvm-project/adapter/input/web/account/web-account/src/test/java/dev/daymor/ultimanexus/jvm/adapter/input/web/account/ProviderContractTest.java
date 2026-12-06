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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.ProviderNotLinkedException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.ProviderLink;

import static org.assertj.core.api.Assertions.assertThat;

/** What the provider routes answer: the refusals they map and the document they send. */
class ProviderContractTest {

    /** The status of a missing resource. */
    private static final int NOT_FOUND = 404;

    /** The status of a conflict. */
    private static final int CONFLICT = 409;

    /** A provider. */
    private static final String GOOGLE = "google";

    /** The key of an identity at that provider. */
    private static final String KEY = "google:1084417";

    @Test
    void shouldAnswerProviderTheAccountDoesNotHaveWithNotFound() {

        final AccountProblem absent = AccountProblems.of(new ProviderNotLinkedException()).orElseThrow();

        assertThat(absent.status()).isEqualTo(NOT_FOUND);
        assertThat(absent.body().getTitle()).isEqualTo("provider_not_linked");
    }

    @Test
    void shouldAnswerLastWayToSignInWithConflict() {

        final AccountProblem last = AccountProblems.of(new LastSignInMethodException()).orElseThrow();

        assertThat(last.status()).isEqualTo(CONFLICT);
        assertThat(last.body().getTitle()).isEqualTo("last_sign_in_method");
    }

    @Test
    void shouldListIdentitiesWithTheirKeyDateAndWhetherTheyCanBeRemoved() {

        final Instant linked = Instant.parse("2026-10-01T09:00:00Z");

        final AccountResponses.Providers body
            = AccountResponses.providers(List.of(new ProviderLink(GOOGLE, KEY, linked, false)));

        assertThat(body.providers()).containsExactly(new AccountResponses.Provider(GOOGLE, KEY, linked, false));
    }
}
