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
 * Defines the application-layer input port for the link / unlink
 * vocabulary on a join entity.
 *
 * <p>
 * The single port type
 * {@link dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink}
 * provides a default implementation of the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.link.Linkable}
 * contract that delegates to an
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink}.
 * Application services only need to supply the output port and a
 * {@link dev.daymor.ultimanexus.jvm.application.contract.link.JoinFactory}
 * — the link / unlink delegation is handled automatically.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.port.input.link;

import org.jspecify.annotations.NullMarked;
