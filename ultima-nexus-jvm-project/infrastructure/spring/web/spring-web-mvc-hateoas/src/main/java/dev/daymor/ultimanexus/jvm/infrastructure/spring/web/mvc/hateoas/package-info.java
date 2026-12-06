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
 * Spring MVC runtime for HATEOAS responses.
 *
 * <p>
 * This package holds the framework-side machinery the generated
 * {@code {Entity}LinkBuilder} extends or composes with: the
 * per-request URL prefix cache, the cursor-aware paged model
 * shape, and the base helper that translates a vendor-neutral
 * {@code LinkBag} into the active hypermedia format. Generated
 * code calls into these types via static factories; users of the
 * framework do not normally interact with them directly.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.hateoas;

import org.jspecify.annotations.NullMarked;
