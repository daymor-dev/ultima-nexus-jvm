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
 * Defines the application-layer output port for the link / unlink
 * vocabulary on a join entity.
 *
 * <p>
 * The single port type
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink}
 * is the outbound contract that the application layer uses to
 * persist or remove a link between an owner entity {@code O} and
 * a target entity {@code T} through a join entity {@code J}
 * keyed by a composite key {@code K}. Infrastructure adapters
 * (typically Spring Data join repositories) implement this
 * interface, mapping the calls to the underlying persistence
 * mechanism.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.output.link;

import org.jspecify.annotations.NullMarked;
