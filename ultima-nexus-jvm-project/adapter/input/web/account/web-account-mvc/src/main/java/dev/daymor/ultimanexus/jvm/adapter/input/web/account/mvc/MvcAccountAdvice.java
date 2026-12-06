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

import java.util.List;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.daymor.ultimanexus.jvm.adapter.input.web.account.AccountProblems;
import dev.daymor.ultimanexus.jvm.adapter.input.web.account.Replies;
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
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

/**
 * Answers the refusals of the account controllers as RFC 9457 problems that reveal nothing about which accounts exist,
 * and a call that did not complete within its bound as {@code 503}.
 *
 * <p>
 * It applies to the account controllers only, so the application's own error handling is untouched.
 * </p>
 *
 * {@snippet :
 *
 * // 401 application/problem+json {"title":"sign_in_refused", ...}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestControllerAdvice(assignableTypes = {
    MvcSessionController.class, MvcStepUpController.class, MvcRegistrationController.class, MvcAccountController.class,
    MvcProviderController.class
})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class MvcAccountAdvice {

    /**
     * Answers an account refusal.
     *
     * @param  refusal the refusal a service failed with.
     * @return         the problem answer.
     */
    @ExceptionHandler({
        SignInRefusedException.class, RefreshRefusedException.class, StepUpRequiredException.class,
        OneTimeTokenRefusedException.class, InvalidAccountRequestException.class, RegistrationClosedException.class,
        AccountConflictException.class, AccountDeletionRefusedException.class, AccountDeletionBusyException.class,
        ProviderNotLinkedException.class, LastSignInMethodException.class, EmailRequiredException.class
    })
    public ResponseEntity<Object> refused(final RuntimeException refusal) {

        return Replies.problem(AccountProblems.of(refusal).orElseThrow(), List.of());
    }

    /**
     * Answers a call that did not complete within its bound.
     *
     * @param  timeout what gave up waiting.
     * @return         {@code 503}, saying nothing about the request.
     */
    @ExceptionHandler(CallBlockingException.class)
    public ResponseEntity<Object> unavailable(final CallBlockingException timeout) {

        return Replies.problem(AccountProblems.unavailable(), List.of());
    }
}
