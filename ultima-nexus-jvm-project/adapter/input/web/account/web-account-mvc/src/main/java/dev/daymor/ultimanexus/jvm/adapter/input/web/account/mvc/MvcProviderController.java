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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account.mvc;

import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountResponses;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Caller;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Carrier;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Fields;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.LinkedProviders;

/**
 * The routes of the providers a signed-in person signs in with, on the servlet stack: the list, and the removal of one.
 *
 * <p>
 * Removing a provider needs a recent sign-in, answered with the RFC 9470 challenge when stale, and is refused with
 * {@code 409} when it would leave the account no way to sign in and {@code 404} when the account has no such link.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/auth/account/providers Authorization: Bearer ...
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.account.web.path:/auth}")
public class MvcProviderController {

    /** The field name of the provider. */
    private static final String PROVIDER = "provider";

    /** Lists and removes the providers. */
    private final LinkedProviders providers;

    /** Waits for the services. */
    private final Blocking blocking;

    /**
     * Creates the controller.
     *
     * @param providers   lists and removes the providers.
     * @param callTimeout the longest a call waits for a service, positive.
     */
    public MvcProviderController(final LinkedProviders providers, final Duration callTimeout) {

        this.providers = Objects.requireNonNull(providers, "providers");
        this.blocking = new Blocking(callTimeout);
    }

    /**
     * The providers linked to the signed-in account.
     *
     * @param  jwt the access token.
     * @return     one entry per provider with the date it was linked and whether it can be removed now.
     */
    @GetMapping(AccountRoutes.PROVIDERS)
    public ResponseEntity<Object> list(@AuthenticationPrincipal final @Nullable Jwt jwt) {

        final Caller caller = Caller.of(jwt);

        return Replies
            .ok(AccountResponses.providers(blocking.maybe(AccountRoutes.PROVIDERS, providers.of(caller.accountId()))
                .orElseThrow(SignInRefusedException::new)));
    }

    /**
     * Removes a provider from the signed-in account. It needs a recent sign-in.
     *
     * @param  site     the fetch-metadata header of the call.
     * @param  provider the provider's name as listed.
     * @param  jwt      the access token.
     * @return          {@code 204}; {@code 404} when the account has no link there; {@code 409} when it would be left
     *                  without a way to sign in.
     */
    @DeleteMapping(AccountRoutes.PROVIDER)
    public ResponseEntity<Object> remove(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @PathVariable(PROVIDER) final String provider, @AuthenticationPrincipal final @Nullable Jwt jwt) {

        if (Carrier.of(site) == Carrier.REFUSED) {

            return Replies.crossSite();
        }

        final Caller caller = Caller.of(jwt);

        blocking.done(AccountRoutes.PROVIDER,
            providers.remove(caller.accountId(), caller.claims(), Fields.text(provider, PROVIDER, Fields.NAME)));
        return Replies.noContent();
    }
}
