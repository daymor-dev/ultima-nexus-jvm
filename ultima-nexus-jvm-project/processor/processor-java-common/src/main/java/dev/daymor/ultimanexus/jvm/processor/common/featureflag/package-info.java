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
 * Vendor-neutral feature-flag metadata for the annotation processor.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.processor.common.featureflag.SourceFeatureFlagReader}
 * reads the {@code @FeatureFlag} annotation off an entity or a business
 * action into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.featureflag.FeatureFlagConfig},
 * which the layer-specific emitters consume to gate the surface they
 * generate. Nothing here names a transport or a flag vendor, so the same
 * resolved metadata drives the blocking, reactive, frontend, and
 * typed-client emitters alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.featureflag;

import org.jspecify.annotations.NullMarked;
