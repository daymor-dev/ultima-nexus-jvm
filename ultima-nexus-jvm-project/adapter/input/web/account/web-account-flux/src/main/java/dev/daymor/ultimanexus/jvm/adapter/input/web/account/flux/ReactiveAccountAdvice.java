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

/**
 * Answers the refusals of the account controllers with RFC 9457 problems, ahead of the application's general error
 * handling.
 *
 * <p>
 * Scoped to the account controllers, so it changes nothing for the rest of the application, and ordered first so
 * the general advice never turns a sign-in refusal into something else.
 * </p>
 *
 * {@snippet :
 *
 * // a wrong password: 401 {"title":"sign_in_refused", ...}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestControllerAdvice(assignableTypes = {
    ReactiveSessionController.class, ReactiveStepUpController.class, ReactiveRegistrationController.class,
    ReactiveAccountController.class, ReactiveProviderController.class
})
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ReactiveAccountAdvice {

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
}
