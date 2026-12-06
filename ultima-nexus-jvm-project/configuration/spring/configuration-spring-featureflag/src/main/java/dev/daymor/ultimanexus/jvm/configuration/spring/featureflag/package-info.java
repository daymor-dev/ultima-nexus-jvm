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
 * Feature-flag auto-configuration.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.featureflag.FeatureFlagProperties}
 * exposes the {@code ultima-nexus.feature-flags.*} rules an operator
 * retunes per environment, and
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.featureflag.FeatureFlagAutoConfig}
 * wires the configuration-backed provider as the zero-infrastructure
 * default, steps aside for a managed backend when one is present, and
 * adds the reactive peer plus the tenant-aware evaluation subject.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import org.jspecify.annotations.NullMarked;
