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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The per-address limit on the account routes, for an application that configured a low one.
 *
 * <p>
 * Not part of {@link AccountJourneys}: the other journeys make many requests from one address and need a limit above
 * them, while this one needs a limit it can exceed. An application runs it in a context of its own.
 * </p>
 *
 * {@snippet :
 *
 * @SpringBootTest(webEnvironment = RANDOM_PORT, properties = "ultima-nexus.account.web.rate-limit.limit=10/minute")
 * class AccountRateLimitFT implements RateLimitJourneys {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface RateLimitJourneys extends AccountJourneyContext {

    /** The status of a client that exceeded its limit. */
    int TOO_MANY_REQUESTS = 429;

    /** The most requests the journey sends before it gives up looking for the limit. */
    int ATTEMPTS = 200;

    /**
     * The requests a minute the application allows one address.
     *
     * @return the configured limit.
     */
    int allowedPerMinute();

    @Test
    default void shouldAnswerTooManyRequestsOnceOneAddressExceedsItsLimit() {

        final AccountApi api = AccountApi.nativeClient(port());
        int served = 0;
        AccountAnswer last = api.signIn(uniqueName(), PASSWORD);

        while (last.status() != TOO_MANY_REQUESTS && served < ATTEMPTS) {

            served++;
            last = api.signIn(uniqueName(), PASSWORD);
        }

        assertThat(last.status()).isEqualTo(TOO_MANY_REQUESTS);
        assertThat(served).isLessThanOrEqualTo(allowedPerMinute());
        assertThat(last.header("Retry-After")).isNotNull();
        assertThat(api.signIn(uniqueName(), PASSWORD).status()).isEqualTo(TOO_MANY_REQUESTS);
    }
}
