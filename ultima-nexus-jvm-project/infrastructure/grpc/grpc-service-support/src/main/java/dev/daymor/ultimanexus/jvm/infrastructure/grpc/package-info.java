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
 * Runtime support for the generated gRPC service implementations.
 *
 * <p>
 * A generated service holds no use-case logic — it calls the same input
 * ports the REST controller calls. What it does need is the small amount
 * of transport plumbing that would otherwise be duplicated into every
 * generated class: translating a framework exception into the gRPC status
 * a client understands, converting an identifier between the entity's key
 * type and the text a protobuf message carries it as, streaming a
 * reactive publisher to a response observer without discarding
 * back-pressure, collecting a client-streamed upload into the batch a
 * bulk use case accepts, and binding each call's tenant around every
 * callback of the call.
 * </p>
 *
 * <p>
 * Nothing here depends on an application framework: the package names
 * only gRPC's own types and the framework's neutral contracts, so the
 * same support serves whichever framework hosts the generated service.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import org.jspecify.annotations.NullMarked;
