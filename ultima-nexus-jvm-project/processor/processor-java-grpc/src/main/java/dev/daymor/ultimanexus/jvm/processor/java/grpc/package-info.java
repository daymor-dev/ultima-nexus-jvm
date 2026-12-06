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
 * Application-framework-neutral gRPC emission for the Ultima Nexus
 * entity generator.
 *
 * <p>
 * This package owns the whole gRPC surface an entity publishes: the
 * {@code .proto} contract renderer and writer, the protobuf type
 * mapping and the text codecs that carry a value proto3 has no scalar
 * for, the naming that keeps the contract and the implementation in
 * agreement, and the service implementation whose procedures drive the
 * entity's input ports. Over a DTO topology the service converts its
 * messages to and from the same request and response records the REST
 * controller binds, through the same generated mapper, so both transports
 * apply the topology's read-only and write-only decisions identically.
 * </p>
 *
 * <p>
 * Nothing here names an application framework. The one decision that
 * belongs to the host — how a generated service is registered as a
 * component — is contributed through
 * {@link dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtension},
 * so the same emitters serve Spring today and another framework
 * without being forked. A
 * {@code ProcessorLayeringTest} guards that boundary.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import org.jspecify.annotations.NullMarked;
