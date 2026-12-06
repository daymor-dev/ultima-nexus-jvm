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
 * Vendor-neutral resolution of the {@code @PersistencePolicy} annotation into a
 * {@link dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective}
 * the code generator uses to emit each entity's persistence-policy binding bean.
 *
 * <p>
 * Carries no persistence-backend or Spring type — the directive is the
 * developer's policy selection only; the operator's tunable values live in
 * runtime configuration.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.persistence;

import org.jspecify.annotations.NullMarked;
