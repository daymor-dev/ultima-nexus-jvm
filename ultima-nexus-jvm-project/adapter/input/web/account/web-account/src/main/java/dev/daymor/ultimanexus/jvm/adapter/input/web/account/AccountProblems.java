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

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountConflictException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionBusyException;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDeletionRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.EmailRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.InvalidAccountRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.account.LastSignInMethodException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.ProviderNotLinkedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RegistrationClosedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;

/**
 * Maps the account refusals to RFC 9457 problems.
 *
 * <p>
 * One refusal has one answer whatever its cause: a sign-in that fails because the username is unknown, the password
 * wrong, the account locked, disabled or unconfirmed is the same {@code 401}, and a code that does not work is the
 * same {@code 400} whether it was unknown, spent, expired or meant for another purpose. A deletion the application
 * refuses is a {@code 409} under the application's own code, and one that could not get its lock a {@code 503}. A
 * step-up refusal is the
 * RFC 9470 challenge so a client knows to ask for the password again. A mail-dependent journey on an emailless account
 * is a {@code 409} {@code email_required}.
 * </p>
 *
 * {@snippet :
 *
 * Optional<AccountProblem> problem = AccountProblems.of(failure);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AccountProblems {

    /** The challenge of every {@code 401}. */
    private static final String BEARER = "Bearer";

    private AccountProblems() {

        // Not instantiable
    }

    /**
     * The answer to a failure.
     *
     * @param  failure what the flow failed with.
     * @return         the answer, or empty when the failure is not an account refusal and belongs to the
     *                 application's general error handling.
     */
    public static Optional<AccountProblem> of(final Throwable failure) {

        return switch (failure) {

            case final SignInRefusedException refused
                -> Optional.of(answer(HttpStatus.UNAUTHORIZED, refused.getCode(), refused.getMessage(), BEARER));
            case final RefreshRefusedException refused
                -> Optional.of(answer(HttpStatus.UNAUTHORIZED, refused.getCode(), refused.getMessage(), BEARER));
            case final StepUpRequiredException stepUp
                -> Optional.of(answer(HttpStatus.UNAUTHORIZED, stepUp.getCode(), stepUp.getMessage(),
                    BEARER + " error=\"" + stepUp.getCode() + "\", max_age=" + stepUp.maxAge().toSeconds()));
            case final OneTimeTokenRefusedException refused
                -> Optional.of(answer(HttpStatus.BAD_REQUEST, refused.getCode(), refused.getMessage(), null));
            case final InvalidAccountRequestException invalid -> Optional.of(invalid(invalid));
            case final RegistrationClosedException closed
                -> Optional.of(answer(HttpStatus.FORBIDDEN, closed.getCode(), closed.getMessage(), null));
            case final ProviderNotLinkedException absent
                -> Optional.of(answer(HttpStatus.NOT_FOUND, absent.getCode(), absent.getMessage(), null));
            case final LastSignInMethodException last
                -> Optional.of(answer(HttpStatus.CONFLICT, last.getCode(), last.getMessage(), null));
            case final EmailRequiredException missing
                -> Optional.of(answer(HttpStatus.CONFLICT, missing.getCode(), missing.getMessage(), null));
            case final AccountConflictException conflict
                -> Optional.of(answer(HttpStatus.CONFLICT, conflict.getCode(), conflict.getMessage(), null));
            case final AccountDeletionRefusedException refused
                -> Optional.of(answer(HttpStatus.CONFLICT, refused.getCode(), refused.getMessage(), null));
            case final AccountDeletionBusyException busy
                -> Optional.of(answer(HttpStatus.SERVICE_UNAVAILABLE, busy.getCode(), busy.getMessage(), null));
            default -> Optional.empty();
        };
    }

    /**
     * The answer to a browser call another origin caused.
     *
     * @return a {@code 403} problem.
     */
    public static AccountProblem crossSite() {

        return answer(HttpStatus.FORBIDDEN, "cross_site_refused", "This request must come from the page's own origin.",
            null);
    }

    /**
     * The answer to a call that did not complete within its bound. It says nothing about the account or the request.
     *
     * @return a {@code 503} problem.
     */
    public static AccountProblem unavailable() {

        return answer(HttpStatus.SERVICE_UNAVAILABLE, "service_unavailable",
            "The request could not be completed in time. Try again later.", null);
    }

    private static AccountProblem invalid(final InvalidAccountRequestException invalid) {

        return new AccountProblem(HttpStatus.BAD_REQUEST.value(), invalid.getCode(), invalid.getMessage(), null,
            invalid.reasons());
    }

    private static AccountProblem answer(
        final HttpStatus status, final String code, final String detail, final @Nullable String challenge) {

        return new AccountProblem(status.value(), code, detail, challenge, List.of());
    }
}
