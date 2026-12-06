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

package dev.daymor.ultimanexus.jvm.processor.common.resilience;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves a {@link ResilienceDirective} from the {@code @Resilience}
 * annotation on a source entity.
 *
 * <p>
 * Returns {@link ResilienceDirective#absent()} when the annotation is missing.
 * When present, the reader copies the {@code policy()} name verbatim — it
 * neither validates the name against runtime configuration (the processor
 * cannot see {@code ultima-nexus.resilience.*}) nor rejects an unknown one; an
 * undefined name degrades gracefully to the {@code default} policy at startup.
 * Unknown attributes are tolerated for forward compatibility.
 * </p>
 *
 * {@snippet :
 * ResilienceDirective directive = ResilienceReader.resolve(typeElement);
 *
 * if (directive.present()) {
 *
 *     // this entity's operations are guarded by directive.policyName()
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ResilienceDirective
 * @see    dev.daymor.ultimanexus.jvm.annotation.Resilience
 * @since  0.9.0
 */
public final class ResilienceReader {

    /** The {@code @Resilience} annotation FQN. */
    private static final String RESILIENCE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Resilience";

    /** {@code policy} attribute name. */
    private static final String POLICY_ATTR = "policy";

    private ResilienceReader() {

        // Not instantiable
    }

    /**
     * Resolves the resilience directive from a language-neutral declaration.
     *
     * {@snippet :
     *
     * ResilienceDirective directive = ResilienceReader.resolve(sourceType);
     * }
     *
     * @param  sourceType the annotated declaration.
     * @return            the resolved directive — never {@code null}
     */
    public static ResilienceDirective resolve(final SourceType sourceType) {

        return sourceType.annotation(RESILIENCE_FQN)
            .map(annotation -> new ResilienceDirective(true, annotation.stringValue(POLICY_ATTR).orElse("")))
            .orElseGet(ResilienceDirective::absent);
    }
}
