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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.account;

import java.time.Duration;

import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountJourneys;

/**
 * The standard account journeys, run against this example's configuration over HTTP.
 *
 * <p>
 * Registration and confirmation, sign-in, the rotation of the refresh token with reuse detection and a single winner
 * under concurrency, sign-out everywhere, password reset and change, a change of address with the report link, the
 * step-up before a deletion, answers that reveal nothing, and the cookies and the cross-site refusal of a browser.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountJourneysFT extends AccountFixture implements AccountJourneys {

    @Override
    public Duration stepUpWindow() {

        return STEP_UP_WINDOW;
    }
}
