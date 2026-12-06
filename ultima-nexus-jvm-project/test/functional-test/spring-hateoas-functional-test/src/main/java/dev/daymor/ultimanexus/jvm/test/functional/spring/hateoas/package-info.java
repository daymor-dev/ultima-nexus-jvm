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
 * Functional test interfaces for HAL / HATEOAS-shaped responses.
 *
 * <p>
 * Provides {@link FTHateoasTestBase} (shared template methods)
 * and {@link FTHateoasLinksTest} (default tests asserting
 * {@code _links.self} / {@code _links.update} /
 * {@code _links.delete} rel presence and {@code _embedded}
 * collection shape on responses emitted by Spring HATEOAS-backed
 * controllers).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.hateoas;

import org.jspecify.annotations.NullMarked;
