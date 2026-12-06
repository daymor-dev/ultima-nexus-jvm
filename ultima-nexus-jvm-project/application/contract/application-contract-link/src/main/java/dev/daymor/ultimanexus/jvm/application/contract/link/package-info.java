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
 * Defines the link contracts for the application layer.
 *
 * <p>
 * This package contains framework-agnostic types describing the
 * link / unlink vocabulary on a join entity that connects an
 * owner entity {@code O} to a target entity {@code T} through a
 * composite key {@code K}. It is the write-side contract for
 * many-to-many relationships in the Ultima Nexus hexagonal
 * architecture and has no runtime dependency on any persistence
 * or web framework.
 * </p>
 *
 * <p>
 * Primary types:
 * </p>
 * <ul>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.link.Linkable}
 * — the capability contract: {@code link(O, T)}, {@code unlink(K)},
 * {@code existsLink(K)}.</li>
 * <li>{@link dev.daymor.ultimanexus.jvm.application.contract.link.LinkRequest}
 * — the inbound payload threaded through adapter pipelines.</li>
 * </ul>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.link;

import org.jspecify.annotations.NullMarked;
