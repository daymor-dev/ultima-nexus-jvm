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
 * Functional test interfaces for the {@code @Relationship} link
 * lifecycle.
 *
 * <p>
 * Provides {@link FTRelationshipLinkTest} — default tests asserting the
 * link / unlink / existence vocabulary a {@code @ManyToMany}
 * relationship with {@code link = true} exposes as sub-resource
 * endpoints under {@code {basePath}/{ownerId}/{relationship}}:
 * {@code PUT /{targetId}} links, {@code DELETE /{targetId}} unlinks,
 * {@code HEAD /{targetId}} checks existence, and the
 * {@code /count} / collection endpoints reflect the current link set.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.relationshiplink;

import org.jspecify.annotations.NullMarked;
