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

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AcceptedLocales;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AuthCookies;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Caller;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Carrier;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Fields;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountDeletion;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountProfiles;
import dev.daymor.ultimanexus.jvm.infrastructure.account.FirstPassword;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The routes of a signed-in person's own account: profile, password, username, address and deletion.
 *
 * <p>
 * Every route needs the access token. The ones that change who the person is or how they sign in also need a recent
 * sign-in or the current password; a stale one is answered with the RFC 9470 challenge. A change of password ends
 * every other session and hands the requesting device a fresh pair.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/auth/account Authorization: Bearer ...
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.account.web.path:/auth}")
public class ReactiveAccountController {

    /** The field name of a code. */
    private static final String CODE = "code";

    /** The field name of the new password. */
    private static final String NEW_PASSWORD = "newPassword";

    /** The field name of the current password. */
    private static final String CURRENT_PASSWORD = "currentPassword";

    /** Reads the profile. */
    private final AccountProfiles profiles;

    /** Deletes the account. */
    private final AccountDeletion deletion;

    /** Changes the password. */
    private final PasswordChanges passwordChanges;

    /** Sets the first password. */
    private final FirstPassword firstPassword;

    /** Changes the username and the address. */
    private final IdentifierChanges identifiers;

    /** Builds a browser's cookies. */
    private final AuthCookies cookies;

    /**
     * Creates the controller.
     *
     * @param profiles        reads the profile.
     * @param deletion        deletes the account.
     * @param passwordChanges changes the password.
     * @param firstPassword   sets the first password.
     * @param identifiers     changes the username and the address.
     * @param cookies         builds a browser's cookies.
     */
    public ReactiveAccountController(
        final AccountProfiles profiles, final AccountDeletion deletion, final PasswordChanges passwordChanges,
        final FirstPassword firstPassword, final IdentifierChanges identifiers, final AuthCookies cookies) {

        this.profiles = Objects.requireNonNull(profiles, "profiles");
        this.deletion = Objects.requireNonNull(deletion, "deletion");
        this.passwordChanges = Objects.requireNonNull(passwordChanges, "passwordChanges");
        this.firstPassword = Objects.requireNonNull(firstPassword, "firstPassword");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
        this.cookies = Objects.requireNonNull(cookies, "cookies");
    }

    /**
     * The signed-in account with the providers linked to it.
     *
     * @param  jwt the access token.
     * @return     the profile.
     */
    @GetMapping(AccountRoutes.ACCOUNT)
    public Mono<ResponseEntity<Object>> profile(@AuthenticationPrincipal final @Nullable Jwt jwt) {

        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(profiles.of(caller.accountId())))
            .switchIfEmpty(Mono.error(SignInRefusedException::new))
            .map(Replies::ok);
    }

    /**
     * Deletes the account. It needs a recent sign-in: a stale one is answered with the RFC 9470 challenge, and the
     * caller
     * proves the password again through the re-authentication route.
     *
     * @param  site the fetch-metadata header of the call.
     * @param  jwt  the access token.
     * @return      {@code 204}, expiring a browser's cookies.
     */
    @DeleteMapping(AccountRoutes.ACCOUNT)
    public Mono<ResponseEntity<Object>> delete(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @AuthenticationPrincipal final @Nullable Jwt jwt) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(deletion.delete(caller.accountId(), caller.claims(), null)))
            .then(Mono.fromSupplier(() -> Replies.noContent(Replies.cleared(carrier, cookies))));
    }

    /**
     * Mails the code that confirms a change of password.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  jwt      the access token.
     * @return          {@code 202}.
     */
    @PostMapping(AccountRoutes.PASSWORD_CHANGE_CODE)
    public Mono<ResponseEntity<Object>> passwordChangeCode(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @AuthenticationPrincipal final @Nullable Jwt jwt) {

        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow
                .toMono(passwordChanges.requestCode(caller.accountId(), AcceptedLocales.orEnglish(language))))
            .then(Mono.fromSupplier(Replies::accepted));
    }

    /**
     * Changes the password with the current one and the mailed code.
     *
     * @param  site     the fetch-metadata header of the call.
     * @param  language the {@code Accept-Language} header.
     * @param  jwt      the access token.
     * @param  body     the current password, the code and the new password.
     * @return          the fresh pair of the requesting device; every other session has ended.
     */
    @PostMapping(AccountRoutes.PASSWORD_CHANGE)
    public Mono<ResponseEntity<Object>> changePassword(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.ChangePassword body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(passwordChanges.changePassword(caller.accountId(),
                Fields.text(body.currentPassword(), CURRENT_PASSWORD, Fields.PASSWORD),
                Fields.text(body.code(), CODE, Fields.NAME),
                Fields.text(body.newPassword(), NEW_PASSWORD, Fields.PASSWORD), AcceptedLocales.orEnglish(language))))
            .map(pair -> Replies.tokens(pair, carrier, cookies));
    }

    /**
     * Gives an account created by a federated sign-in its first password. It needs a recent sign-in.
     *
     * @param  site     the fetch-metadata header of the call.
     * @param  language the {@code Accept-Language} header.
     * @param  jwt      the access token.
     * @param  body     the password.
     * @return          the fresh pair of the requesting device; every other session has ended.
     */
    @PostMapping(AccountRoutes.PASSWORD_SET)
    public Mono<ResponseEntity<Object>> addFirstPassword(
        @RequestHeader(name = Carrier.HEADER, required = false) final @Nullable String site,
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.NewPassword body) {

        final Carrier carrier = Carrier.of(site);

        if (carrier == Carrier.REFUSED) {

            return Mono.just(Replies.crossSite());
        }
        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(firstPassword.add(caller.accountId(), caller.claims(),
                Fields.text(body.newPassword(), NEW_PASSWORD, Fields.PASSWORD), AcceptedLocales.orEnglish(language))))
            .map(pair -> Replies.tokens(pair, carrier, cookies));
    }

    /**
     * Changes the username. It needs a recent sign-in or the current password.
     *
     * @param  jwt  the access token.
     * @param  body the new username and, when the sign-in is not recent, the current password.
     * @return      {@code 204}, or {@code 409} when the name is taken.
     */
    @PostMapping(AccountRoutes.USERNAME_CHANGE)
    public Mono<ResponseEntity<Object>> changeUsername(
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.ChangeUsername body) {

        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(identifiers.changeUsername(caller.accountId(), caller.claims(),
                Fields.optional(body.currentPassword(), CURRENT_PASSWORD, Fields.PASSWORD),
                Fields.text(body.username(), "username", Fields.NAME))))
            .then(Mono.fromSupplier(Replies::noContent));
    }

    /**
     * Starts a change of address: a code goes to the new address. It needs a recent sign-in or the current password.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  jwt      the access token.
     * @param  body     the new address and, when the sign-in is not recent, the current password.
     * @return          {@code 202} whether or not another account has the address.
     */
    @PostMapping(AccountRoutes.EMAIL_CHANGE)
    public Mono<ResponseEntity<Object>> requestEmailChange(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.ChangeEmail body) {

        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(identifiers.requestEmailChange(caller.accountId(), caller.claims(),
                Fields.optional(body.currentPassword(), CURRENT_PASSWORD, Fields.PASSWORD),
                Fields.text(body.email(), "email", Fields.EMAIL), AcceptedLocales.orEnglish(language))))
            .then(Mono.fromSupplier(Replies::accepted));
    }

    /**
     * Completes a change of address with the code sent to the new address.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  jwt      the access token.
     * @param  body     the code.
     * @return          {@code 204}, or {@code 400} for a code that does not work.
     */
    @PostMapping(AccountRoutes.EMAIL_CHANGE_CONFIRM)
    public Mono<ResponseEntity<Object>> confirmEmailChange(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @AuthenticationPrincipal final @Nullable Jwt jwt, @RequestBody final AccountRequests.Code body) {

        return Mono.fromSupplier(() -> Caller.of(jwt))
            .flatMap(caller -> ReactorFlow.toMono(identifiers.confirmEmailChange(caller.accountId(),
                Fields.text(body.code(), CODE, Fields.NAME), AcceptedLocales.orEnglish(language))))
            .then(Mono.fromSupplier(Replies::noContent));
    }
}
