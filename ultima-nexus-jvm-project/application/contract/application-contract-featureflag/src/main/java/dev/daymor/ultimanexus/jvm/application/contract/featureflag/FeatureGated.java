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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * The runtime marker a gated endpoint carries.
 *
 * <p>
 * The user-facing {@code @FeatureFlag} is source-retained, so the code
 * generator copies its resolved values onto this marker and the gate
 * reads them per request without reflecting over an annotation that no
 * longer exists at runtime — the same arrangement the rate-limit marker
 * uses.
 * </p>
 *
 * <p>
 * It lives beside the evaluation contracts rather than in a transport
 * module because a generated controller carries it on <b>every</b>
 * transport: a blocking controller is gated by a servlet interceptor and
 * a reactive one by a web filter, and neither stack should have to put
 * the other's dependencies on the classpath merely to compile the marker
 * the generator stamped.
 * </p>
 *
 * <p>
 * <b>Resolution order.</b> The gate reads the <b>method-level</b> marker
 * first and falls back to the <b>class-level</b> one, so a single gated
 * action overrides the entity-wide flag for that endpoint alone.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagPort
 * @since  0.9.0
 */
@Target({
    ElementType.TYPE, ElementType.METHOD
})
@Retention(RetentionPolicy.RUNTIME)
public @interface FeatureGated {

    /**
     * The flag governing the annotated endpoint.
     *
     * @return the flag name
     */
    String value();

    /**
     * The decision applied when the flag cannot be evaluated.
     *
     * @return the fallback decision
     */
    boolean fallback() default false;

    /**
     * Whether the flag is evaluated against the caller's tenant.
     *
     * @return whether tenant-scoped evaluation applies
     */
    boolean tenantAware() default true;
}
