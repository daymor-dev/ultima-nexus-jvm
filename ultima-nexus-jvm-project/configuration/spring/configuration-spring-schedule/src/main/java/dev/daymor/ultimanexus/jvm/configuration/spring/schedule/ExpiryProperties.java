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

package dev.daymor.ultimanexus.jvm.configuration.spring.schedule;

import java.time.Duration;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicies;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;

/**
 * The expiry tuning keys under {@code ultima-nexus.schedule.tasks.<name>.*}.
 *
 * <p>
 * An {@code @Expires} entity declares how long its rows are kept and how much one purge run deletes; the
 * environment retunes those per purge with {@code retention}, {@code batch-size} and {@code max-batches}, next to
 * the cadence keys of {@link ScheduleProperties}. A purge that also deletes rows spent before they expire is retuned
 * with {@code spent-retention}. A member left unset keeps the declared value. The values are
 * checked by {@link ExpiryPolicy}, so a batch size or count outside its cap stops the application at start-up
 * instead of producing an unbounded delete.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.schedule.tasks.login-attempt-expiry.retention=7d
 * ultima-nexus.schedule.tasks.login-attempt-expiry.batch-size=500
 * ultima-nexus.schedule.tasks.login-attempt-expiry.max-batches=20
 * }
 *
 * @param  tasks the tuning of each purge, keyed by schedule name
 * @author       Malcolm Rozé
 * @see          ScheduleProperties
 * @since        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.schedule")
public record ExpiryProperties(@DefaultValue Map<String, Tuning> tasks) {

    /**
     * Canonical constructor copying the tuning, so the bound map cannot be changed through this record.
     *
     * @param tasks the tuning of each purge, keyed by schedule name.
     */
    public ExpiryProperties {

        tasks = Map.copyOf(tasks);
    }

    /**
     * Returns the policies of the purges with this tuning applied.
     *
     * @return a resolver replacing the configured members of each declared policy.
     */
    public ExpiryPolicies toPolicies() {

        return this::resolve;
    }

    private ExpiryPolicy resolve(final String name, final ExpiryPolicy declared) {

        final Tuning tuning = tasks.get(name);

        if (tuning == null) {

            return declared;
        }

        try {

            return tuning.apply(declared);
        } catch (final IllegalArgumentException invalid) {

            throw new IllegalArgumentException(
                "Invalid expiry tuning for the purge '" + name + "': " + invalid.getMessage(), invalid);
        }
    }

    /**
     * The tuning of one purge.
     *
     * @param  retention      how long past its expiry a row is kept, or {@code null} to keep the declared one
     * @param  batchSize      the most rows one delete statement removes, or {@code null}
     * @param  maxBatches     the most delete statements one run issues, or {@code null}
     * @param  spentRetention how long past its spent moment a row is kept, or {@code null}
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record Tuning(
        @Nullable Duration retention, @Nullable Integer batchSize, @Nullable Integer maxBatches,
        @Nullable Duration spentRetention) {

        private ExpiryPolicy apply(final ExpiryPolicy declared) {

            return new ExpiryPolicy(Objects.requireNonNullElse(retention, declared.retention()),
                Objects.requireNonNullElse(batchSize, declared.batchSize()),
                Objects.requireNonNullElse(maxBatches, declared.maxBatches()),
                Objects.requireNonNullElse(spentRetention, declared.spentRetention()));
        }
    }
}
