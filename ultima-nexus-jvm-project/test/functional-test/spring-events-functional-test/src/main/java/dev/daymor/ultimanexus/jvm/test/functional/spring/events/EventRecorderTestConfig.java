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

package dev.daymor.ultimanexus.jvm.test.functional.spring.events;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Registers the framework-generic {@link FTEventRecorder} so a functional test
 * observes the application's real {@code @Events} publishing without a
 * hand-written per-entity listener.
 *
 * <p>
 * The generated functional test imports this configuration whenever the entity
 * carries {@code @Events}. Every layer the application generates runs unchanged;
 * the recorder is an additional after-commit listener alongside the application's
 * own consumers, so it observes the same events they receive.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, EventRecorderTestConfig.class
 * })
 * class ArticleFT {
 *     // the @Events publish path runs against the recorder
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTEventRecorder
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class EventRecorderTestConfig {

    /**
     * Registers the after-commit event recorder the test can assert against.
     *
     * @return the event recorder.
     */
    @Bean
    public FTEventRecorder ftEventRecorder() {

        return new FTEventRecorder();
    }
}
