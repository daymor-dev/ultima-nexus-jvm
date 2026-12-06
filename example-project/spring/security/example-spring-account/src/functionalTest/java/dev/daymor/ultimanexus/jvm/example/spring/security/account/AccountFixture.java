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

package dev.daymor.ultimanexus.jvm.example.spring.security.account;

import java.time.Duration;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.notification.NotificationPort;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.CapturedAccountMails;

/**
 * The application every account functional test drives: the real servlet stack (Spring MVC and JDBC) over a real
 * PostgreSQL database, with a notification port that keeps the mails so the tests can read the codes.
 *
 * <p>
 * The tests extend this class so they share one application. The step-up window is short enough to wait out, the
 * route limit high enough for the whole suite to run from one address, and a first administrator is configured so
 * its sign-in can be tested.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "ultima-nexus.account.web.rate-limit.limit=1000/minute", "ultima-nexus.account.tokens.step-up-max-age=3s",
    "ultima-nexus.account.bootstrap.username=admin",
    "ultima-nexus.account.bootstrap.password=correct horse battery staple 42"
})
@Import({
    PostgresContainerTestConfig.class, AccountFixture.CapturedMailsConfig.class
})
class AccountFixture {

    /** The step-up window the fixture configures. */
    static final Duration STEP_UP_WINDOW = Duration.ofSeconds(3);

    /** Links an identity the way a federated sign-in would have. */
    private static final String LINK
        = "INSERT INTO account_federated_link (id, account_id, provider, federated_key, created_at) "
            + "SELECT :id, id, :provider, :key, now() FROM local_account WHERE lower(username) = lower(:name)";

    /** The port the application listens on. */
    @LocalServerPort
    private int listeningPort;

    /** The mails the application sent. */
    @Autowired
    private CapturedAccountMails captured;

    /** Writes the link. */
    @Autowired
    private JdbcClient jdbc;

    /**
     * The port the application listens on.
     *
     * @return the port.
     */
    public int port() {

        return listeningPort;
    }

    /**
     * Links an identity at a provider to the account of a username.
     *
     * @param username the account's username.
     * @param provider the provider's name.
     * @param key      the identity's key.
     */
    public void linkProvider(final String username, final String provider, final String key) {

        jdbc.sql(LINK)
            .param("id", UUID.randomUUID())
            .param("provider", provider)
            .param("key", key)
            .param("name", username)
            .update();
    }

    /**
     * The mails the application sent.
     *
     * @return the inbox.
     */
    public CapturedAccountMails mails() {

        return captured;
    }

    /**
     * Replaces the application's notification port with one that keeps the mails.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class CapturedMailsConfig {

        /**
         * The inbox.
         *
         * @return a new inbox.
         */
        @Bean
        CapturedAccountMails capturedAccountMails() {

            return new CapturedAccountMails();
        }

        /**
         * The port the account flows mail through.
         *
         * @param  inbox the inbox.
         * @return       the port recording into it.
         */
        @Bean
        NotificationPort capturedNotificationPort(final CapturedAccountMails inbox) {

            return inbox.blocking();
        }
    }
}
