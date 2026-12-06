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

package dev.daymor.ultimanexus.jvm.test.functional.spring;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * A PostgreSQL container that Spring cannot stop: it keeps running until the JVM exits.
 *
 * <p>
 * Spring Boot's Testcontainers support closes every {@code Startable} bean when its context is
 * destroyed, whatever {@code destroyMethod} the bean declares, and the TestContext cache destroys the
 * least recently used context once it overflows. A container shared by every context cannot survive
 * that: a context that was evicted would stop the server under the contexts still using it, and the next
 * context to import it would start it again — empty, on a new port — while the databases this JVM had
 * already provisioned are still recorded as present, so the application fails with
 * {@code database "..." does not exist}.
 * </p>
 *
 * <p>
 * Making {@link #stop()} a no-op gives the container the lifetime a shared one needs. Nothing is leaked:
 * the Testcontainers Ryuk sidecar removes the container when the JVM exits, and a container marked
 * reusable is left running on purpose.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    PostgresContainerTestConfig
 * @since  0.9.0
 */
final class SharedPostgresContainer extends PostgreSQLContainer {

    /**
     * Creates the container; it is not started.
     *
     * @param image the image to run.
     */
    SharedPostgresContainer(final DockerImageName image) {

        super(image);
    }

    /** Does nothing: the container is shared by every context and stops with the JVM, not with a context. */
    @Override
    public void stop() {

        // Deliberately empty, see the class documentation.
    }
}
