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

package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Boots the GraphQL transport example.
 *
 * <p>
 * {@code ./gradlew :example-spring-graphql:bootRun} starts its own
 * database through Docker Compose and serves the generated schema at
 * {@code /graphql}, with GraphiQL at {@code /graphiql} for exploring it.
 * Every request authenticates with a bearer token signed with the
 * configured secret, and {@link Invoice}'s roles are enforced on each of
 * its fields.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class GraphQlExampleApplication {

    private GraphQlExampleApplication() {

        // Default constructor
    }

    /**
     * Starts the application.
     *
     * @param args the command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(GraphQlExampleApplication.class, args);
    }
}
