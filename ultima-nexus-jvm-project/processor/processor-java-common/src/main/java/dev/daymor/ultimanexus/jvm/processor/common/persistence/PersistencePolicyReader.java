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

package dev.daymor.ultimanexus.jvm.processor.common.persistence;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link PersistencePolicyDirective} from the
 * {@code @PersistencePolicy} annotation on a source entity.
 *
 * <p>
 * Returns {@link PersistencePolicyDirective#absent()} when the annotation is
 * missing. When present, the reader copies the {@code retry()} policy name and
 * the two opt-in flags verbatim — it neither validates the name against runtime
 * configuration (the processor cannot see {@code ultima-nexus.persistence.*}) nor
 * rejects an unknown one; an undefined name degrades gracefully to the
 * {@code default} policy at startup. Unknown attributes are tolerated for forward
 * compatibility.
 * </p>
 *
 * {@snippet :
 * PersistencePolicyDirective directive = PersistencePolicyReader.resolve(typeElement);
 *
 * if (directive.present() && directive.readReplica()) {
 *
 *     // this entity's reads route to the replica
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistencePolicyDirective
 * @see    dev.daymor.ultimanexus.jvm.annotation.PersistencePolicy
 * @since  0.9.0
 */
public final class PersistencePolicyReader {

    /** The {@code @PersistencePolicy} annotation FQN. */
    private static final String PERSISTENCE_POLICY_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistencePolicy";

    /** {@code retry} attribute name. */
    private static final String RETRY_ATTR = "retry";

    /** {@code readReplica} attribute name. */
    private static final String READ_REPLICA_ATTR = "readReplica";

    /** {@code portMetrics} attribute name. */
    private static final String PORT_METRICS_ATTR = "portMetrics";

    private PersistencePolicyReader() {

        // Not instantiable
    }

    /**
     * Resolves the persistence policy from a language-neutral declaration.
     *
     * {@snippet :
     *
     * PersistencePolicyDirective directive = PersistencePolicyReader.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved directive — never {@code null}
     */
    public static PersistencePolicyDirective resolve(final SourceType sourceType) {

        final Optional<SourceAnnotation> policy = sourceType.annotation(PERSISTENCE_POLICY_FQN);

        if (policy.isEmpty()) {

            return PersistencePolicyDirective.absent();
        }
        final SourceAnnotation annotation = policy.get();
        return new PersistencePolicyDirective(true, annotation.stringValue(RETRY_ATTR).orElse(""),
            annotation.booleanValue(READ_REPLICA_ATTR).orElse(false),
            annotation.booleanValue(PORT_METRICS_ATTR).orElse(false));
    }
}
