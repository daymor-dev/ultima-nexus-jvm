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

/**
 * Why a flag evaluated the way it did.
 *
 * <p>
 * A bare boolean makes an unexpected rollout impossible to diagnose:
 * "off" could mean the flag is deliberately disabled, that this tenant
 * was excluded, that the caller fell outside the rollout percentage, or
 * that the backend was unreachable and a safe default was applied.
 * Those four situations call for four different responses from an
 * operator, so the decision carries the distinction and the framework
 * surfaces it as an observability tag.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FlagDecision
 * @since  0.9.0
 */
public enum FlagReason {

    /** The flag is defined and enabled for this subject. */
    ENABLED,

    /** The flag is defined and disabled outright. */
    DISABLED,

    /** The flag is enabled globally but not for this subject's tenant. */
    TENANT_EXCLUDED,

    /** The subject's bucket falls outside the rollout percentage. */
    ROLLOUT_EXCLUDED,

    /** No rule is defined for this flag, so the declared default applied. */
    NOT_FOUND,

    /**
     * The backend could not be consulted, so the declared default
     * applied — the decision is a fallback, not an evaluation.
     */
    ERROR
}
