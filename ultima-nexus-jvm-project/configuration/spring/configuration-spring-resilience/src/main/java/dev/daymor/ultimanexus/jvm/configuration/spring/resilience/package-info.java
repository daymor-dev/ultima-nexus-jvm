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
 * Auto-configuration for the inbound-resilience runtime.
 *
 * <p>
 * Binds the operator's {@code ultima-nexus.resilience.*} values, resolves each
 * entity's selected policy name against them, and registers the bean
 * post-processor that wraps every generated service a {@code @Resilience}
 * binding names. Because the guard sits on the service rather than on a
 * transport handler, one concurrency bound and call budget protect REST,
 * messaging, CLI, and the reactive stack together.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import org.jspecify.annotations.NullMarked;
