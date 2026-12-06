/*
 * Copyright (C) 2026 daymor.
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

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Indexes the job definitions an application declares by kind.
 *
 * <p>
 * A kind names exactly one handler: two handlers declaring the same kind would
 * each claim the other's jobs, so the index refuses them at startup rather
 * than letting the queue run whichever it met first.
 * </p>
 *
 * {@snippet :
 *
 * Map<String, JobDefinition> byKind = JobDefinitions.byKind(List.of(render, transcode));
 * }
 *
 * @author Malcolm Rozé
 * @see    JobDefinition
 * @since  0.9.0
 */
public final class JobDefinitions {

    private JobDefinitions() {

        // Not instantiable
    }

    /**
     * Returns the definitions keyed by kind, in the order given.
     *
     * {@snippet :
     *
     * JobDefinition render = JobDefinitions.byKind(definitions).get("report.render");
     * }
     *
     * @param  definitions           the declared definitions.
     * @return                       an unmodifiable index by kind.
     * @throws IllegalStateException when two definitions declare the same
     *                               kind.
     */
    public static Map<String, JobDefinition> byKind(final Collection<JobDefinition> definitions) {

        final Map<String, JobDefinition> index = new LinkedHashMap<>();

        for (final JobDefinition definition: definitions) {

            if (index.putIfAbsent(definition.kind(), definition) != null) {

                throw new IllegalStateException("Two job handlers declare the kind '"
                    + definition.kind()
                    + "'; each kind must be declared by exactly one handler.");
            }
        }
        return Collections.unmodifiableMap(index);
    }
}
