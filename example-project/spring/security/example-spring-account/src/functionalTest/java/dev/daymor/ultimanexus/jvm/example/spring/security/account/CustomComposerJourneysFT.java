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
import java.util.Objects;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountMailComposer;
import dev.daymor.ultimanexus.jvm.application.contract.account.ComposedMail;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountJourneys;
import dev.daymor.ultimanexus.jvm.test.functional.spring.account.AccountMailSubjects;

/**
 * The standard account journeys against an application that words its own mails: the subjects are not the module's
 * English ones, so the journeys pass only because they read the subjects from the composer under test.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Import(CustomComposerJourneysFT.OwnWording.class)
class CustomComposerJourneysFT extends AccountFixture implements AccountJourneys {

    /** The mail composer of the application under test. */
    @Autowired
    private AccountMailComposer composer;

    @Override
    public Duration stepUpWindow() {

        return STEP_UP_WINDOW;
    }

    @Override
    public AccountMailSubjects subjects() {

        return AccountMailSubjects.of(composer);
    }

    /**
     * Registers a composer with its own subjects; the code stays in the body, as the journeys read it from there.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @TestConfiguration(proxyBeanMethods = false)
    static class OwnWording {

        /**
         * The application's composer.
         *
         * @return a composer whose subjects are the mail types in a house style.
         */
        @Bean
        AccountMailComposer houseComposer() {

            return mail -> new ComposedMail("Acme notice: " + mail.type().name(),
                "Dear member, " + Objects.toString(mail.code(), "nothing to enter") + " thanks");
        }
    }
}
