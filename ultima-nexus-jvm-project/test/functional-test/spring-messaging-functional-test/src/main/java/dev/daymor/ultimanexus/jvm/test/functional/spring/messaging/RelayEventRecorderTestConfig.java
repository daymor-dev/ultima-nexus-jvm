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

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Registers the {@link RelayedEventRecorder} so a store-free messaging
 * entity's functional test observes the events the application relays, with no
 * hand-written listener.
 *
 * <p>
 * The generated relay test imports this configuration next to the test binder.
 * Every generated layer runs unchanged; the recorder is one more listener on the
 * application's own event publication, so it sees exactly what any other
 * consumer of those events receives.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(properties = "spring.cloud.function.definition=telemetrySignalSave")
 * @Import({
 *     PostgresContainerTestConfig.class, TestChannelBinderConfiguration.class, RelayEventRecorderTestConfig.class
 * })
 * class TelemetrySignalMessagingFT implements FTMessagingRelaySaveTest {
 *     // the relayed CREATED event lands in the recorder
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RelayedEventRecorder
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class RelayEventRecorderTestConfig {

    /**
     * Registers the recorder the relay suites assert against.
     *
     * @return the relayed-event recorder
     */
    @Bean
    public RelayedEventRecorder relayedEventRecorder() {

        return new RelayedEventRecorder();
    }
}
