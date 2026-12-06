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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.flux;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountResponses;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.LinkedProviders;
import dev.daymor.ultimanexus.jvm.infrastructure.account.ProviderLink;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/** The provider routes of the reactive stack: who they act for, what they ask the service and how a refusal travels. */
class ReactiveProviderControllerTest {

    /** The longest a test waits. */
    private static final Duration WAIT = Duration.ofSeconds(5);

    /** The minutes of the step-up window. */
    private static final long WINDOW_MINUTES = 5;

    /** The seconds an access token lives. */
    private static final long LIFETIME = 900;

    /** A provider. */
    private static final String GOOGLE = "google";

    /** The key of an identity at that provider. */
    private static final String KEY = "google:1084417";

    /** The providers, mocked. */
    private final LinkedProviders providers = mock(LinkedProviders.class);

    /** The controller under test. */
    private final ReactiveProviderController controller = new ReactiveProviderController(providers);

    private static Jwt tokenOf(final UUID account) {

        return Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .subject(account.toString())
            .claim("sid", UUID.randomUUID().toString())
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(LIFETIME))
            .build();
    }

    @Test
    void shouldListTheProvidersOfTheCallerOnly() {

        final UUID account = UUID.randomUUID();
        final Instant linked = Instant.parse("2026-10-01T09:00:00Z");
        given(providers.of(account))
            .willReturn(ReactorFlow.toFlow(Mono.just(List.of(new ProviderLink(GOOGLE, KEY, linked, true)))));

        final ResponseEntity<Object> reply = controller.list(tokenOf(account)).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.OK.value());
        assertThat(reply.getBody()).isEqualTo(
            new AccountResponses.Providers(List.of(new AccountResponses.Provider(GOOGLE, KEY, linked, true))));
    }

    @Test
    void shouldRefuseTheListWhenNoAccessTokenIsPresentOrTheAccountIsGone() {

        given(providers.of(any())).willReturn(ReactorFlow.toFlow(Mono.empty()));

        assertThatThrownBy(() -> controller.list(null).block(WAIT)).isInstanceOf(SignInRefusedException.class);
        assertThatThrownBy(() -> controller.list(tokenOf(UUID.randomUUID())).block(WAIT))
            .isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldRemoveWithTheClaimsOfTheTokenSoTheStepUpIsChecked() {

        final UUID account = UUID.randomUUID();
        final Jwt jwt = tokenOf(account);
        given(providers.remove(account, jwt.getClaims(), GOOGLE)).willReturn(ReactorFlow.toFlow(Mono.empty()));

        final ResponseEntity<Object> reply = controller.remove(null, GOOGLE, jwt).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.NO_CONTENT.value());
        then(providers).should().remove(account, jwt.getClaims(), GOOGLE);
    }

    @Test
    void shouldNotRemoveWhenTheSignInIsStaleOrItWouldLeaveNoWayIn() {

        given(providers.remove(any(), any(), any()))
            .willReturn(ReactorFlow.toFlow(Mono.error(new StepUpRequiredException(Duration.ofMinutes(WINDOW_MINUTES)))))
            .willReturn(ReactorFlow.toFlow(Mono.error(new LastSignInMethodException())));
        final Jwt jwt = tokenOf(UUID.randomUUID());

        assertThatThrownBy(() -> controller.remove(null, GOOGLE, jwt).block(WAIT))
            .isInstanceOf(StepUpRequiredException.class);
        assertThatThrownBy(() -> controller.remove(null, GOOGLE, jwt).block(WAIT))
            .isInstanceOf(LastSignInMethodException.class);
    }

    @Test
    void shouldRefuseCrossSiteRemovalBeforeTouchingAnything() {

        final ResponseEntity<Object> reply
            = controller.remove("cross-site", GOOGLE, tokenOf(UUID.randomUUID())).block(WAIT);

        assertThat(reply.getStatusCode().value()).isEqualTo(HttpStatus.FORBIDDEN.value());
        verifyNoInteractions(providers);
    }

    @Test
    void shouldRefuseRemovalOfEmptyProviderName() {

        assertThatThrownBy(() -> controller.remove(null, "", tokenOf(UUID.randomUUID())).block(WAIT))
            .isInstanceOf(InvalidAccountRequestException.class);
        verifyNoInteractions(providers);
    }
}
