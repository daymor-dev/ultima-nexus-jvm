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
 * Vendor-neutral HATEOAS response-decoration contracts.
 *
 * <p>
 * This package sits at the framework's web-input adapter layer
 * alongside {@code web-exception}. It holds the
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkContribution}
 * SPI — the seam through which user code (or other framework
 * concerns such as security) attaches additional hypermedia
 * links to a generated entity response without subclassing the
 * generated controller — and the
 * {@link dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas.LinkBag}
 * container that carries the resulting links into the Spring
 * MVC serialization layer. The contract has no runtime
 * dependency on any specific hypermedia format (HAL, HAL-FORMS,
 * Siren, …) so it stays reusable from non-MVC stacks.
 * </p>
 *
 * <p>
 * HATEOAS lives at the web-input adapter layer intentionally —
 * it is a serialization-time response decoration with no
 * use-case semantics, so it has no application-layer
 * input/output ports. The same shape governs
 * {@code web-exception} (RFC 9457 Problem Detail types) and is
 * the framework's convention for cross-cutting web-response
 * concerns that never reach the domain or application layers.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.adapter.input.web.hateoas;

import org.jspecify.annotations.NullMarked;
