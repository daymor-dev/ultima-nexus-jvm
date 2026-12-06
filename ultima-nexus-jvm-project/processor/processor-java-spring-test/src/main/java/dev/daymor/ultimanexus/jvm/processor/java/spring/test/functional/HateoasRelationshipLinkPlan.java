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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.ClassName;

/**
 * Seed recipe for the {@code FTHateoasRelationshipLinksTest} suite.
 *
 * <p>
 * Carries the relationship field name (the HAL rel the generated link
 * builder advertises), the target source type whose
 * {@code {Target}TestDataBuilder} seeds the link target, and the target
 * collection-path fragment the relationship href must contain.
 * </p>
 *
 * @param  relationshipField the relationship field name / HAL rel name
 * @param  targetSourceType  the target source type to seed via its
 *                           {@code {Target}TestDataBuilder}
 * @param  hrefFragment      the target collection-path fragment the href
 *                           must contain (e.g. {@code /departments/})
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
record HateoasRelationshipLinkPlan(String relationshipField, ClassName targetSourceType, String hrefFragment) {}
