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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

import java.util.Set;

/**
 * SPI mapping a {@link OperationDescriptor} to the set of
 * {@link ResponseCode}s the framework's code-generator should
 * advertise on the corresponding controller method via Swagger
 * {@code @ApiResponses}.
 *
 * <p>
 * Centralising status-code policy here keeps it independent of any
 * persistence backend or web framework: future tiers (jOOQ, JDBC,
 * Mongo) can plug their own implementation, and a future runtime
 * {@code @ExceptionHandler} registry can consume the same SPI as
 * the single source of truth for "what codes can this operation
 * produce". The default implementation is
 * {@link DefaultResponseCodeRegistry}.
 * </p>
 *
 * {@snippet :
 *
 * ResponseCodeRegistry registry = DefaultResponseCodeRegistry.INSTANCE;
 *
 * OperationDescriptor descriptor
 *     = new OperationDescriptor(OperationKind.FIND_BY_ID, true, false, false, false, false, false);
 *
 * Set<ResponseCode> codes = registry.codesFor(descriptor);
 * }
 *
 * @author Malcolm Rozé
 * @see    DefaultResponseCodeRegistry
 * @since  0.9.0
 */
@FunctionalInterface
public interface ResponseCodeRegistry {

    /**
     * Returns the set of HTTP response codes the supplied operation
     * may produce, in ascending status order. The returned set is
     * immutable and ordered (typically a {@code LinkedHashSet}
     * wrapper) so callers can iterate it deterministically when
     * emitting {@code @ApiResponses({...})}.
     *
     * @param  descriptor the per-operation input.
     * @return            the set of applicable response codes, in
     *                    ascending status order.
     */
    Set<ResponseCode> codesFor(OperationDescriptor descriptor);
}
