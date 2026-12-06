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

package dev.daymor.ultimanexus.jvm.configuration.spring.grpc;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The gRPC server settings of an application under the {@code ultima-nexus.grpc} prefix.
 *
 * <p>
 * GrpcRuntimePostProcessor translates each key into the Spring-native setting named on the matching component. The
 * native key keeps working and wins where an application sets both. A key left unset contributes nothing.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.grpc.port = 9090
 * ultima-nexus.grpc.reflection-enabled = true
 * }
 *
 * @param  port              the port the gRPC server listens on; translates into {@code spring.grpc.server.port}.
 * @param  reflectionEnabled whether the gRPC reflection service is exposed; translates into
 *                           {@code spring.grpc.server.reflection.enabled}.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
@ConfigurationProperties(prefix = GrpcRuntimeProperties.PREFIX)
public record GrpcRuntimeProperties(@Nullable Integer port, @Nullable Boolean reflectionEnabled) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.grpc";
}
