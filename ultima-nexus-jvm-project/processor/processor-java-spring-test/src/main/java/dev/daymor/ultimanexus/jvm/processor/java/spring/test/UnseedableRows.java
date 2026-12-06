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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses to generate functional suites for an entity whose unique rules no
 * seeded row can be made distinct on.
 *
 * <p>
 * The functional suites store several rows of the entity. A unique rule no row
 * can take a different value on would fail every one of them on its own
 * fixture, reported as a paging or filtering fault; the compilation fails once,
 * here, naming the rule and the two ways out instead.
 * </p>
 *
 * {@snippet :
 *
 * if (config.functional() && UnseedableRows.reported(type, metadata, environment)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UniqueSeedFields#unvariable(EntityMetadata)
 * @since  0.9.0
 */
public final class UnseedableRows {

    private UnseedableRows() {

        // Not instantiable
    }

    /**
     * Reports an error on the entity for each unique rule no seeded row can be
     * made distinct on.
     *
     * @param  type        the annotated entity type the error is reported on.
     * @param  metadata    the entity metadata.
     * @param  environment the processing environment.
     * @return             {@code true} when an error was reported and no suite
     *                     must be generated for the entity.
     */
    public static
        boolean reported(final SourceType type, final EntityMetadata metadata, final SourceEnvironment environment) {

        final List<List<String>> unvariable = UniqueSeedFields.unvariable(metadata);

        for (final List<String> rule: unvariable) {

            final String message = "@GenerateTests cannot seed two distinct rows of "
                + metadata.entitySimpleName()
                + ": no field of its unique rule on ("
                + String.join(", ", rule)
                + ") can take a different value on"
                + " each row (an enum, a boolean, a reference, the owner, the state of a state machine, or a number"
                + " or text whose declared bounds leave fewer than "
                + UniqueSeedFields.CAPACITY
                + " values). Add a"
                + " field the rows can differ on to the rule, or turn the generated functional tests off with"
                + " @GenerateTests(functional = false).";
            environment.error(message, type);
        }
        return !unvariable.isEmpty();
    }
}
