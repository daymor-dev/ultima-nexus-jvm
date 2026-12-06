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

package dev.daymor.ultimanexus.jvm.test.functional.spring.batch;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.kafka.KafkaContainer;

/**
 * Provides a Kafka broker to a functional test whose application drains a
 * Kafka topic.
 *
 * <p>
 * The container is a {@link ServiceConnection}, so Spring Boot points the
 * application's Kafka clients at it — the drain reader's consumer settings and
 * the test's own producer alike — with no property to set. The native broker
 * image is used because it starts in a fraction of the time of the JVM one.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, KafkaContainerTestConfig.class
 * })
 * class PalletFT implements FTBatchDrainTest {
 *     // ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTBatchDrainTest
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class KafkaContainerTestConfig {

    /** The broker image, pinned so a test run never picks up a new broker release unannounced. */
    private static final String KAFKA_IMAGE = "apache/kafka-native:3.8.0";

    /**
     * Declares the Kafka broker container the application connects to.
     *
     * {@snippet :
     *
     * KafkaContainer broker = new KafkaContainerTestConfig().kafka();
     * }
     *
     * @return the broker container, started by the test context
     */
    @Bean
    @ServiceConnection
    public KafkaContainer kafka() {

        return new KafkaContainer(KAFKA_IMAGE);
    }
}
