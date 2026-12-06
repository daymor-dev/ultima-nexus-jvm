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

package dev.daymor.ultimanexus.jvm.application.contract.job;

/**
 * Adjusts a job kind's {@link JobDefinition} from configuration, for handlers the framework generates.
 *
 * <p>
 * A hand-written handler states its own concurrency, deadline and retry policy. A generated one, such as a
 * background derivation, cannot, so it asks the application's tuning once, with the definition it would otherwise
 * run with. {@link #NONE} returns it unchanged, which is what an application that configures nothing gets.
 * </p>
 *
 * {@snippet :
 *
 * JobDefinition definition = tuning.tune(JobDefinition.of("track.stream.derive").withKeyPolicy(JobKeyPolicy.REPLACE));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobDefinition
 * @since  0.9.0
 */
@FunctionalInterface
public interface JobDefinitionTuning {

    /** The tuning that changes nothing. */
    JobDefinitionTuning NONE = definition -> definition;

    /**
     * Returns the definition a kind runs with.
     *
     * @param  defaults what the kind runs with when nothing is configured.
     * @return          the definition to register, validated like any other.
     */
    JobDefinition tune(JobDefinition defaults);
}
