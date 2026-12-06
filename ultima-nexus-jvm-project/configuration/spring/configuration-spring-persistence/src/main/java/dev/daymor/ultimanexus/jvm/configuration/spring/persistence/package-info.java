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
 * Auto-configuration for the framework's persistence-behavior runtime.
 *
 * <p>
 * Binds {@code ultima-nexus.persistence.*} into
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistenceProperties},
 * resolves each entity's {@code @PersistencePolicy} selection against those values
 * via
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistencePolicyResolver},
 * and registers the
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.persistence.PersistenceBehaviorRegistrar}
 * bean post-processor that wraps each generated output-port bean with the retry,
 * read-replica-routing, and port-metrics behaviors the policy carries — additively,
 * with no change to the generated port or service shape.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import org.jspecify.annotations.NullMarked;
