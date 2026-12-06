/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.starter.spring.file.s3;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * An application whose file support is {@code starter-spring-file-s3} and nothing else.
 *
 * <p>
 * It declares no attachment, so {@code files reconcile} looks at no bucket and never calls the object store: what is
 * proved is that the command runs at all, not what it finds.
 * </p>
 *
 * {@snippet :
 *
 * // java -cp <test classpath> ReconcileApplication files reconcile
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class ReconcileApplication {

    private ReconcileApplication() {

        // Started through main only
    }

    /**
     * Starts the application.
     *
     * @param args the command line, such as {@code files reconcile}.
     */
    public static void main(final String[] args) {

        SpringApplication.run(ReconcileApplication.class, args);
    }
}
