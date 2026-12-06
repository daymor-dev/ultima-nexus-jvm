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
 * Focused annotation-driven example demonstrating the gRPC transport.
 *
 * <p>
 * A single {@code @ExposeGrpc} declaration generates the {@code .proto} contract, the unary procedures, and a
 * server-streaming collection read, all driving the same use-case core the REST transport would.
 * </p>
 *
 * <p>
 * Every call authenticates with a bearer token, as over REST, and a {@code @Secured} entity's role matrix is
 * enforced per procedure. An {@code @OwnedBy} entity is narrowed to the calling subject on every procedure.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.transport.grpc;

import org.jspecify.annotations.NullMarked;
