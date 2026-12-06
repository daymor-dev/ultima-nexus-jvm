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
 * Vendor-neutral feature-flag contracts.
 *
 * <p>
 * Defines the framework-agnostic surface a gated capability is switched
 * through:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort}
 * (the evaluation seam) and its reactive peer
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFeatureFlagPort},
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext}
 * (the subject a decision is made against, carrying the stable targeting
 * key a rollout buckets on),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule}
 * (the operator-owned enablement, tenant scoping and rollout percentage),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason}
 * (the outcome and why it was reached), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureDisabledException}
 * (the failure a caller meets at a closed operation).
 * </p>
 *
 * <p>
 * No type here depends on Spring, a transport, or a flag vendor, so a
 * config-driven backend and a managed platform reached through the
 * OpenFeature provider interface implement the same contract as peers.
 * That separation is what lets the same annotated source run unchanged
 * while the rule behind a flag differs between environments.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import org.jspecify.annotations.NullMarked;
