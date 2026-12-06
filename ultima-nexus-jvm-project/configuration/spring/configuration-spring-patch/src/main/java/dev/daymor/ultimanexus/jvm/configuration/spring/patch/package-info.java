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
 * Spring Boot auto-configuration for partial-update HTTP payloads.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.patch.PatchAutoConfig}
 * binds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchProperties}
 * from {@code ultima-nexus.patch.*} application properties and
 * registers the
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.PatchContentTypeNegotiator},
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.MergePatchParser},
 * and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.JsonPatchParser}
 * beans. The serializer-agnostic
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.patch.BodyDeserializer}
 * bean is supplied by a sibling Jackson- or DSL-JSON-specific
 * configuration module — the parsers register conditionally on its
 * presence.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.patch;

import org.jspecify.annotations.NullMarked;
