/*
 * Copyright (C) 2026 daymor.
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
 * Auto-configuration of the opt-in semantic-search endpoint.
 *
 * <p>
 * Nothing is registered until {@code ultima-nexus.ai.semantic-search.enabled=true} together with the pgvector store
 * ({@code ultima-nexus.ai.pgvector.enabled=true}). An application declares one {@link SemanticCollection} bean per
 * searchable collection; the endpoint {@code GET /{collection}/semantic-search} then serves it on Spring MVC and on
 * WebFlux alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import org.jspecify.annotations.NullMarked;
