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
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AcceptedLocales;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRequests;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountRoutes;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Fields;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegisterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.account.AccountRegistration;
import dev.daymor.ultimanexus.jvm.infrastructure.account.IdentifierChanges;
import dev.daymor.ultimanexus.jvm.infrastructure.account.PasswordRecovery;

/**
 * The public routes of registration and recovery, on the servlet stack. None reveals whether an address or a name is
 * known: the ones that take an address answer the same {@code 202} whatever the service did.
 *
 * {@snippet :
 *
 * // POST /api/auth/register {"username":"malcolm","email":"m@example.org","password":"..."}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.account.web.path:/auth}")
public class MvcRegistrationController {

    /** The field name of a code. */
    private static final String CODE = "code";

    /** The field name of an address. */
    private static final String EMAIL = "email";

    /** The field name of a password. */
    private static final String NEW_PASSWORD = "newPassword";

    /** Registers and confirms addresses. */
    private final AccountRegistration registration;

    /** Recovers passwords. */
    private final PasswordRecovery recovery;

    /** Reverts a reported change of address. */
    private final IdentifierChanges identifiers;

    /** Waits for the services. */
    private final Blocking blocking;

    /**
     * Creates the controller.
     *
     * @param registration registers and confirms addresses.
     * @param recovery     recovers passwords.
     * @param identifiers  reverts a reported change of address.
     * @param callTimeout  the longest a call waits for a service, positive.
     */
    public MvcRegistrationController(
        final AccountRegistration registration, final PasswordRecovery recovery, final IdentifierChanges identifiers,
        final Duration callTimeout) {

        this.registration = Objects.requireNonNull(registration, "registration");
        this.recovery = Objects.requireNonNull(recovery, "recovery");
        this.identifiers = Objects.requireNonNull(identifiers, "identifiers");
        this.blocking = new Blocking(callTimeout);
    }

    /**
     * Registers an account.
     *
     * @param  language the {@code Accept-Language} header, for the language of the mails.
     * @param  body     the username, address and password.
     * @return          {@code 202}.
     */
    @PostMapping(AccountRoutes.REGISTER)
    public ResponseEntity<Object> register(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @RequestBody final AccountRequests.Register body) {

        final RegisterRequest request = new RegisterRequest(Fields.text(body.username(), "username", Fields.NAME),
            Fields.text(body.email(), EMAIL, Fields.EMAIL), Fields.text(body.password(), "password", Fields.PASSWORD),
            AcceptedLocales.orEnglish(language));

        blocking.done(AccountRoutes.REGISTER, registration.register(request));
        return Replies.accepted();
    }

    /**
     * Confirms an address with the mailed code.
     *
     * @param  body the code.
     * @return      {@code 204}, or {@code 400} for a code that does not work.
     */
    @PostMapping(AccountRoutes.EMAIL_VERIFY)
    public ResponseEntity<Object> verifyEmail(@RequestBody final AccountRequests.Code body) {

        blocking.done(AccountRoutes.EMAIL_VERIFY,
            registration.verifyEmail(Fields.text(body.code(), CODE, Fields.NAME)));
        return Replies.noContent();
    }

    /**
     * Mails a new confirmation code.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  body     the address.
     * @return          {@code 202} whether or not the address is registered.
     */
    @PostMapping(AccountRoutes.EMAIL_RESEND)
    public ResponseEntity<Object> resend(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @RequestBody final AccountRequests.Email body) {

        blocking.done(AccountRoutes.EMAIL_RESEND, registration
            .resendVerification(Fields.text(body.email(), EMAIL, Fields.EMAIL), AcceptedLocales.orEnglish(language)));
        return Replies.accepted();
    }

    /**
     * Mails a password reset code.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  body     the address.
     * @return          {@code 202} whether or not the address is registered.
     */
    @PostMapping(AccountRoutes.PASSWORD_FORGOT)
    public ResponseEntity<Object> forgot(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @RequestBody final AccountRequests.Email body) {

        blocking.done(AccountRoutes.PASSWORD_FORGOT,
            recovery.forgot(Fields.text(body.email(), EMAIL, Fields.EMAIL), AcceptedLocales.orEnglish(language)));
        return Replies.accepted();
    }

    /**
     * Sets a new password with the mailed code. It signs nobody in and ends every session of the account.
     *
     * @param  language the {@code Accept-Language} header.
     * @param  body     the code and the new password.
     * @return          {@code 204}, or {@code 400} for a code that does not work or a password the policy refuses.
     */
    @PostMapping(AccountRoutes.PASSWORD_RESET)
    public ResponseEntity<Object> reset(
        @RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) final @Nullable String language,
        @RequestBody final AccountRequests.Reset body) {

        final String code = Fields.text(body.code(), CODE, Fields.NAME);
        final String password = Fields.text(body.newPassword(), NEW_PASSWORD, Fields.PASSWORD);

        blocking.done(AccountRoutes.PASSWORD_RESET,
            recovery.reset(code, password, AcceptedLocales.orEnglish(language)));
        return Replies.noContent();
    }

    /**
     * Reverts a change of address its owner did not make, and ends every session.
     *
     * @param  body the code from the notice sent to the old address.
     * @return      {@code 204}, or {@code 400} for a code that does not work.
     */
    @PostMapping(AccountRoutes.EMAIL_CHANGE_REPORT)
    public ResponseEntity<Object> reportEmailChange(@RequestBody final AccountRequests.Code body) {

        blocking.done(AccountRoutes.EMAIL_CHANGE_REPORT,
            identifiers.reportEmailChange(Fields.text(body.code(), CODE, Fields.NAME)));
        return Replies.noContent();
    }
}
