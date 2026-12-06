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

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.CapturedAccountMails;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.RateLimitJourneys;

/**
 * The per-address limit on the account routes, in an application configured with a low one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "ultima-nexus.account.web.rate-limit.limit=" + AccountRateLimitFT.LIMIT + "/minute")
@Import({
    PostgresContainerTestConfig.class, AccountFixture.CapturedMailsConfig.class
})
class AccountRateLimitFT implements RateLimitJourneys {

    /** The requests a minute the application allows one address. */
    static final int LIMIT = 10;

    /** The port the application listens on. */
    @LocalServerPort
    private int listeningPort;

    /** The mails the application sent. */
    @Autowired
    private CapturedAccountMails captured;

    @Override
    public int port() {

        return listeningPort;
    }

    @Override
    public CapturedAccountMails mails() {

        return captured;
    }

    @Override
    public Duration stepUpWindow() {

        return AccountFixture.STEP_UP_WINDOW;
    }

    @Override
    public int allowedPerMinute() {

        return LIMIT;
    }
}
