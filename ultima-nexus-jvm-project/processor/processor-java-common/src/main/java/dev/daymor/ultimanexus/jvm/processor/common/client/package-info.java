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
 * The backend-neutral typed-client endpoint model.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor}
 * and
 * {@link dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter},
 * with
 * {@link dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind}
 * saying how each operation's payload crosses the wire — the unified,
 * language-neutral description of the endpoints a generated typed client
 * calls. A client emitter reads a flat list of descriptors rather than
 * re-deriving the endpoint shape from the controller generators, so a Java
 * emitter renders it today and a future emitter for another target language
 * reads the same model.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.client;

import org.jspecify.annotations.NullMarked;
