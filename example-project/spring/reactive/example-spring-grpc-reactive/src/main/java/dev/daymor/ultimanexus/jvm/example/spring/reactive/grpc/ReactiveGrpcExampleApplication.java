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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.grpc;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Runs the reactive gRPC example.
 *
 * <p>
 * The application starts its own PostgreSQL database through Docker
 * Compose and serves the generated services on the gRPC port, with
 * server reflection enabled so a client such as {@code grpcurl} can
 * discover them without holding a copy of the {@code .proto}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class ReactiveGrpcExampleApplication {

    private ReactiveGrpcExampleApplication() {

        // Default constructor
    }

    /**
     * Starts the application.
     *
     * @param args the command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(ReactiveGrpcExampleApplication.class, args);
    }
}
