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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinitionTuning;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;

/**
 * Spring Boot auto-configuration tuning the job definitions of generated background derivations from
 * {@code ultima-nexus.file.derivation.jobs}.
 *
 * <p>
 * Active when the job contract is on the classpath, which is when an application derives in the background at all.
 * The generated handlers ask for the {@link JobDefinitionTuning} bean once, when they are created; an application
 * that declares its own bean replaces this one. Values are checked when the bean is created, so a definition no job
 * could run with fails the start instead of the first job.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.file.derivation.jobs[track.stream.derive].concurrency=2
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivationJobProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(JobDefinitionTuning.class)
@EnableConfigurationProperties(DerivationJobProperties.class)
public class DerivationJobTuningAutoConfig {

    /**
     * Registers the tuning read from the properties.
     *
     * @param  properties the bound {@code ultima-nexus.file.derivation.*} properties.
     * @return            the tuning generated derivation handlers apply to their job definitions.
     */
    @Bean
    @ConditionalOnMissingBean(JobDefinitionTuning.class)
    public JobDefinitionTuning ultimaNexusDerivationJobTuning(final DerivationJobProperties properties) {

        final Map<String, DerivationJobProperties.Job> jobs = properties.jobs();

        // Every configured kind is checked now, against the defaults it would otherwise run with.
        jobs.forEach((kind, job) -> apply(JobDefinition.of(kind), job));

        return defaults -> {

            final DerivationJobProperties.Job job = jobs.get(defaults.kind());

            if (job == null) {

                return defaults;
            }

            return apply(defaults, job);
        };
    }

    private static JobDefinition apply(final JobDefinition defaults, final DerivationJobProperties.Job job) {

        JobDefinition tuned = defaults;

        if (job.concurrency() != null) {

            tuned = tuned.withConcurrency(job.concurrency());
        }

        if (job.deadline() != null) {

            tuned = tuned.withDeadline(job.deadline());
        }

        return tuned.withRetryPolicy(retryPolicy(tuned.retryPolicy(), job));
    }

    private static JobRetryPolicy retryPolicy(final JobRetryPolicy defaults, final DerivationJobProperties.Job job) {

        return new JobRetryPolicy(valueOr(job.maxAttempts(), defaults.maxAttempts()),
            valueOr(job.initialDelay(), defaults.initialDelay()), valueOr(job.multiplier(), defaults.multiplier()),
            valueOr(job.maxDelay(), defaults.maxDelay()));
    }

    private static <T> T valueOr(final @Nullable T configured, final T fallback) {

        if (configured == null) {

            return fallback;
        }

        return configured;
    }
}
