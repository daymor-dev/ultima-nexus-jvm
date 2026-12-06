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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.messaging.SubscribableChannel;

/**
 * Registers the {@link MessagingFailureRecorder} on the application's
 * {@code errorChannel}, so every generated messaging functional test can prove
 * the commands it sends were accepted.
 *
 * <p>
 * Spring Cloud Stream publishes a consumer's exhausted failure to the
 * application-wide {@code errorChannel}, a publish-subscribe channel; the
 * recorder is one more subscriber, next to the default error logger, so the
 * application's own error handling runs unchanged.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=orderSave;orderUpdate;orderDelete")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class, MessagingFailureRecorderTestConfig.class
 * })
 * class OrderMessagingFT implements FTMessagingWriteTest {
 *     // every sendMessage(..) fails the test when the consumer refused the command
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingFailureRecorder
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class MessagingFailureRecorderTestConfig {

    /** The bean name Spring Integration gives the application-wide error channel. */
    private static final String ERROR_CHANNEL = "errorChannel";

    /**
     * Registers the recorder and subscribes it to the error channel.
     *
     * @param  errorChannel the application-wide error channel consumer failures
     *                      are published to
     * @return              the failure recorder
     */
    @Bean
    public MessagingFailureRecorder messagingFailureRecorder(
        @Qualifier(ERROR_CHANNEL) final SubscribableChannel errorChannel) {

        final MessagingFailureRecorder recorder = new MessagingFailureRecorder();
        errorChannel.subscribe(recorder);
        return recorder;
    }
}
