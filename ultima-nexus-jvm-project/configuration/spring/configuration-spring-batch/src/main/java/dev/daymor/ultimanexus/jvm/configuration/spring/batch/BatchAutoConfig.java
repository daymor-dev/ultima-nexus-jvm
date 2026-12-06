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

import org.springframework.batch.core.launch.JobOperator;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.SpringBatchJobPort;

/**
 * Spring Boot auto-configuration wiring the framework's batch port.
 *
 * <p>
 * Registers the {@link SpringBatchJobPort} as the {@link BatchJobPort} the
 * generated batch-trigger endpoints inject, so a generated
 * {@code {Entity}BatchController} has a backend to run its import / export job
 * through. The port is contributed only when the batch infrastructure is on
 * the classpath ({@code @ConditionalOnClass(JobOperator.class)}), a
 * {@link JobOperator} bean has been auto-configured (Spring Boot supplies one
 * once a {@code DataSource} is present), {@code ultima-nexus.batch.enabled} is
 * not {@code false}, and no application-supplied port is already present.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BatchProperties
 * @see    SpringBatchJobPort
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(JobOperator.class)
@ConditionalOnProperty(prefix = "ultima-nexus.batch", name = "enabled", havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(BatchProperties.class)
public class BatchAutoConfig {

    /**
     * Registers the Spring Batch backend fulfilling the batch port.
     *
     * @param  jobOperator the auto-configured batch operator.
     * @param  beanFactory the factory the named job beans are resolved from.
     * @return             the batch port backed by Spring Batch.
     */
    @Bean
    @ConditionalOnBean(JobOperator.class)
    @ConditionalOnMissingBean
    public BatchJobPort ultimaNexusBatchJobPort(final JobOperator jobOperator, final ListableBeanFactory beanFactory) {

        return new SpringBatchJobPort(jobOperator, beanFactory);
    }
}
