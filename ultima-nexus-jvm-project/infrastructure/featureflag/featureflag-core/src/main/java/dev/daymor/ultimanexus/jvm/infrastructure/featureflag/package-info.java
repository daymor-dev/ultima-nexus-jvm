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

/**
 * The backend-neutral feature-flag runtime.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.ConfigFeatureFlagProvider}
 * evaluates a named rule's enablement, tenant allow-list and percentage
 * rollout from the application's own configuration — the backend that
 * needs no flag platform;
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.RolloutBucket}
 * assigns the stable bucket a partial rollout tests, derived from the
 * flag name and the subject's targeting key so exposure neither
 * flickers between requests nor lands on the same cohort for every
 * flag; and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.TenantFlagContextFactory}
 * builds the evaluation subject from the tenant bound to the current
 * unit of work.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import org.jspecify.annotations.NullMarked;
