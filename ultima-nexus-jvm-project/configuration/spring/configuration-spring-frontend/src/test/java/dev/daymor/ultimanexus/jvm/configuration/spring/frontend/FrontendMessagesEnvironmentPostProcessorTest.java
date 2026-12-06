/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import org.junit.jupiter.api.Test;
import org.springframework.core.Ordered;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the message-basename contribution.
 *
 * <p>
 * The behaviour under test is the difference between appending and defaulting: a
 * plain default is discarded the moment an application declares a basename of its
 * own, which would leave the framework's shipped bundle unread in every
 * application that had one.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendMessagesEnvironmentPostProcessorTest {

    /** Spring's default basename followed by the framework's own. */
    private static final String SPRING_THEN_FRAMEWORK = "messages,ultima-nexus-messages";

    /** The processor under test. */
    private final FrontendMessagesEnvironmentPostProcessor processor = new FrontendMessagesEnvironmentPostProcessor();

    // A messages.properties exists on this module's test classpath, so the default basename is
    // named alongside the framework's. The test resource is the fixture: without it this asserts the
    // other branch, below.
    @Test
    void shouldKeepSpringsOwnDefaultWhenTheApplicationShipsThatBundle() {

        final MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY))
            .isEqualTo(SPRING_THEN_FRAMEWORK);
    }

    // The branch this module's own test classpath cannot reach any other way: an application with
    // no messages.properties must NOT have that basename named for it, because Spring then logs
    // "ResourceBundle not found" on every lookup for a bundle nobody asked for.
    @Test
    void shouldNameOnlyTheFrameworkBundleWhenTheApplicationShipsNone() {

        final MockEnvironment environment = new MockEnvironment();
        final FrontendMessagesEnvironmentPostProcessor withoutBundle = new FrontendMessagesEnvironmentPostProcessor() {

            @Override
            boolean hasDefaultBundle() {

                return false;
            }
        };

        withoutBundle.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY))
            .isEqualTo(FrontendMessagesEnvironmentPostProcessor.FRAMEWORK_BASENAME);
    }

    // The case a plain default would get wrong: the application's own bundle must survive, and it
    // must come first so a key it defines overrides the framework's wording.
    @Test
    void shouldAppendToTheBasenamesAnApplicationAlreadyDeclared() {

        final MockEnvironment environment
            = new MockEnvironment().withProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY, "app-texts");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY))
            .isEqualTo("app-texts,ultima-nexus-messages");
    }

    @Test
    void shouldPreserveEveryDeclaredBasenameInOrder() {

        final MockEnvironment environment = new MockEnvironment()
            .withProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY, "first, second ,third");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY))
            .isEqualTo("first,second,third,ultima-nexus-messages");
    }

    @Test
    void shouldLeaveTheValueAloneWhenTheFrameworkBundleIsAlreadyListed() {

        final MockEnvironment environment = new MockEnvironment()
            .withProperty(FrontendMessagesEnvironmentPostProcessor.BASENAME_KEY, SPRING_THEN_FRAMEWORK);

        processor.postProcessEnvironment(environment, null);

        assertThat(
            environment.getPropertySources().contains(FrontendMessagesEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
            .isFalse();
    }

    @Test
    void shouldRunLastSoAnyOtherContributionIsAlreadyVisible() {

        assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    }
}
