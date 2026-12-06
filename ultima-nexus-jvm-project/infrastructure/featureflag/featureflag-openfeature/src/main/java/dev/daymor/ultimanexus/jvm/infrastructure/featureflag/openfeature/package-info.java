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
 * The managed feature-flag backend, reached over the OpenFeature
 * standard.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.featureflag.openfeature.OpenFeatureFlagProvider}
 * implements the neutral
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort}
 * over an OpenFeature client. Integrating the standard rather than a
 * vendor SDK means every platform shipping an OpenFeature provider is a
 * supported backend through this one adapter, and the framework never
 * takes a position on which platform an application runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.openfeature;

import org.jspecify.annotations.NullMarked;
