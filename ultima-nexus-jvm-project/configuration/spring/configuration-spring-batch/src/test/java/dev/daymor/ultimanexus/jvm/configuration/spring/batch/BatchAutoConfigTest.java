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

package dev.daymor.ultimanexus.jvm.configuration.spring.batch;

import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.SpringBatchJobPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.file.BatchFileResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the batch auto-config registers the Spring Batch
 * port when an operator is present, honours the enabled toggle, backs off when
 * the application supplies its own port, and stays silent without a batch
 * operator.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BatchAutoConfigTest {

    /** Boot-context runner with the batch auto-configs. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(BatchAutoConfig.class, BatchFileResourceAutoConfig.class));

    @Test
    void shouldRegisterSpringBatchPortWhenOperatorPresent() {

        runner.withUserConfiguration(OperatorConfig.class)
            .run(context -> assertThat(context.getBean(BatchJobPort.class)).isInstanceOf(SpringBatchJobPort.class));
    }

    @Test
    void shouldNotRegisterPortWhenOperatorAbsent() {

        runner.run(context -> assertThat(context).doesNotHaveBean(BatchJobPort.class));
    }

    @Test
    void shouldNotRegisterPortWhenDisabled() {

        runner.withUserConfiguration(OperatorConfig.class)
            .withPropertyValues("ultima-nexus.batch.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(BatchJobPort.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnPort() {

        runner.withUserConfiguration(OperatorConfig.class, CustomPortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BatchJobPort.class).hasBean("customPort"));
    }

    @Test
    void shouldWireFileResourceBridgeWhenStoragePortPresent() {

        runner.withUserConfiguration(OperatorConfig.class, StoragePortConfig.class)
            .run(context -> assertThat(context).hasSingleBean(BatchFileResource.class));
    }

    @Test
    void shouldNotWireFileResourceBridgeWhenStoragePortAbsent() {

        runner.withUserConfiguration(OperatorConfig.class)
            .run(context -> assertThat(context).doesNotHaveBean(BatchFileResource.class));
    }

    @Configuration
    static class OperatorConfig {

        @Bean
        JobOperator jobOperator() {

            return Mockito.mock(JobOperator.class);
        }
    }

    @Configuration
    static class CustomPortConfig {

        @Bean
        BatchJobPort customPort() {

            return request -> {

                throw new UnsupportedOperationException();
            };
        }
    }

    @Configuration
    static class StoragePortConfig {

        @Bean
        FileStoragePort fileStoragePort() {

            return Mockito.mock(FileStoragePort.class);
        }
    }
}
