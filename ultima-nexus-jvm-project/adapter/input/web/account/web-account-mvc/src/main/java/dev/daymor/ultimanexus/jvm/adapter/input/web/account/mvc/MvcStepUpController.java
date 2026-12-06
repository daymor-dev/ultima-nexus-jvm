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
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Caller;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Carrier;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Fields;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountSettings;
import dev.daymor.ultimanexus.jvm.infrastructure.account.RefreshFamilies;
import dev.daymor.ultimanexus.jvm.infrastructure.account.StepUp;

/**
 * The routes of a signed-in caller that act on its sessions, on the servlet stack: ending every one, and proving the
 * password again for the actions that ask for a recent sign-in.
 *
 * {@snippet :
 *
 * // POST /api/auth/reauthenticate {"password":"..."} Authorization: Bearer ...
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.account.web.path:/auth}")
public class MvcStepUpController {

    /** Renews and ends sessions. */
    private final RefreshFamilies families;

    /** Gives a fresh authentication. */
    private final StepUp stepUp;

    /** Builds a browser's cookies. */
    private final AuthCookies cookies;

    /** Gives the lifetime of an access token. */
    private final AccountSettings lifetimes;

    /** Waits for the services. */
    private final Blocking blocking;

    /**
     * Creates the controller.
     *
     * @param families    renews and ends sessions.
     * @param stepUp      gives a fresh authentication.
     * @param cookies     builds a browser's cookies.
     * @param lifetimes   gives the lifetime of an access token.
     * @param callTimeout the longest a call waits for a service, positive.
     */
    public MvcStepUpController(
        final RefreshFamilies families, final StepUp stepUp, final AuthCookies cookies, final AccountSettings lifetimes,
        final Duration callTimeout) {

        this.families = Objects.requireNonNull(families, "families");
        this.stepUp = Objects.requireNonNull(stepUp, "stepUp");
        this.cookies = Objects.requireNonNull(cookies, "cookies");
        this.lifetimes = Objects.requireNonNull(lifetimes, "lifetimes");
        this.blocking = new Blocking(callTimeout);
    }

    /**
     * Ends every session of the signed-in account.
     *
     * @param  site the fetch-metadata header of the call.
     * @param  jwt  the access token.
     * @return      {@code 204}, expiring a browser's cookies.
     */
    @PostMapping(AccountRoutes.SIGN_OUT_ALL)
    public ResponseEntity<Object> signOutAll(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @AuthenticationPrincipal final @Nullable Jwt jwt) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Replies.crossSite();
        }

        final Caller caller = Caller.of(jwt);

        blocking.done(AccountRoutes.SIGN_OUT_ALL, families.endAll(caller.accountId()));
        return Replies.noContent(Replies.cleared(carrier, cookies));
    }

    /**
     * Proves the password again, for the actions that ask for a recent sign-in.
     *
     * @param  site the fetch-metadata header of the call.
     * @param  jwt  the access token.
     * @param  body the current password.
     * @return      a new access token whose {@code auth_time} is now; a browser also receives it as a cookie.
     */
    @PostMapping(AccountRoutes.REAUTHENTICATE)
    public ResponseEntity<Object> reauthenticate(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.Password body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Replies.crossSite();
        }

        final Caller caller = Caller.of(jwt);
        final UUID session = caller.sessionId();

        if (session == null) {

            throw new SignInRefusedException();
        }

        final String token = blocking.one(AccountRoutes.REAUTHENTICATE, stepUp.reauthenticate(caller.accountId(),
            session, Fields.text(body.password(), "password", Fields.PASSWORD)));

        return Replies.reauthenticated(token, lifetimes.accessLifetime().toSeconds(), carrier, cookies);
    }
}
