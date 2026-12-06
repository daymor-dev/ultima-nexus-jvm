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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

/**
 * The generated transport surfaces an application framework can bind a
 * component-registration annotation to.
 *
 * <p>
 * Only the transports whose endpoint class is emitted by a
 * vendor-neutral generator appear here. REST controllers are emitted by
 * the framework's own stack module and carry their binding directly, so
 * they need no SPI round trip.
 * </p>
 *
 * {@snippet :
 *
 * endpoint.addAnnotation(switch (transport) {
 *
 *     case GRPC -> ClassName.get("org.springframework.stereotype", "Service");
 *     case GRAPHQL -> ClassName.get("org.springframework.stereotype", "Controller");
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    TransportBindingExtension
 * @since  0.9.0
 */
public enum TransportKind {

    /** A generated gRPC service implementation. */
    GRPC,

    /** A generated GraphQL controller. */
    GRAPHQL
}
