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
import java.util.Optional;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlocking;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Waits on the request's own thread for a service of the account core, never longer than a bound.
 *
 * <p>
 * The services answer with a {@link Flow.Publisher}; on the servlet stack the stores run each call on the thread that
 * subscribes, so waiting here is a plain blocking call. A service that does not answer within the bound fails with a
 * {@code CallBlockingException}, which the advice answers {@code 503}; the request thread is never held longer.
 * </p>
 *
 * {@snippet :
 *
 * Blocking blocking = new Blocking(Duration.ofSeconds(30));
 *
 * TokenResponse pair = blocking.one(AccountRoutes.SIGN_IN, signIn.signIn(request));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class Blocking {

    /** The longest a call waits. */
    private final Duration bound;

    /**
     * Creates the waiter.
     *
     * @param  bound                    the longest a call waits, positive.
     * @throws IllegalArgumentException when the bound is not positive.
     */
    Blocking(final Duration bound) {

        Objects.requireNonNull(bound, "bound");

        if (bound.isZero() || bound.isNegative()) {

            throw new IllegalArgumentException("the bound of a call must be positive but was " + bound);
        }
        this.bound = bound;
    }

    /**
     * Waits for the one value a service answers with.
     *
     * @param  <T>                   the value's type.
     * @param  what                  what is awaited, for the failure message; never a secret.
     * @param  work                  the service's answer.
     * @return                       the value.
     * @throws IllegalStateException when the service completed without a value, which is a defect of the service.
     */
    <T> T one(final String what, final Flow.Publisher<T> work) {

        return maybe(what, work).orElseThrow(() -> new IllegalStateException(what + " completed without a value"));
    }

    /**
     * Waits for a service that may answer with nothing.
     *
     * @param  <T>  the value's type.
     * @param  what what is awaited, for the failure message; never a secret.
     * @param  work the service's answer.
     * @return      the value, or empty when the service completed with none.
     */
    <T> Optional<T> maybe(final String what, final Flow.Publisher<T> work) {

        return Optional.ofNullable(CallBlocking.await(what, ReactorFlow.toMono(work), bound));
    }

    /**
     * Waits for a service that answers with no value.
     *
     * @param what what is awaited, for the failure message; never a secret.
     * @param work the service's answer.
     */
    void done(final String what, final Flow.Publisher<?> work) {

        CallBlocking.await(what, ReactorFlow.toMono(work).then(), bound);
    }
}
