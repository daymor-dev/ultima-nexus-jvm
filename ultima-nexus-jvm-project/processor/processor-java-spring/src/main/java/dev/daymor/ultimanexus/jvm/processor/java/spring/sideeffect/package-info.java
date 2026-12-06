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
 * Store-keeping side-effect code generation for the Spring CRUD stack.
 *
 * <p>
 * When an entity keeps a relational store for its business rules and also
 * declares a driven side-effect — an AI enrichment ({@code @CallAi}), an
 * outbound HTTP call ({@code @CallHttp}), or a domain-event publish
 * ({@code @ExposeMessaging}) — the side-effect runs woven into the generated
 * service's write overrides around the persisted result, in the same write
 * transaction. {@link dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect.StoreKeepingSideEffects}
 * resolves which side-effects an entity declares and
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect.ServiceSideEffectWeave}
 * emits the overrides.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.sideeffect;

import org.jspecify.annotations.NullMarked;
