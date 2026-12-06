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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Maps an exception class to the framework's error answer, so no hand-written exception handler is needed.
 *
 * <p>
 * Put on any exception class, thrown from any layer: the REST controllers (servlet and reactive) answer an RFC 9457
 * problem with the status, the {@linkplain #code() code} as its title and the {@linkplain #message() message} as its
 * detail; a gRPC procedure answers the nearest gRPC status with the same code in the {@code x-ultima-nexus-code}
 * trailer; a GraphQL field answers the nearest error type with the code as an extension. The exception's own message
 * is never sent unless the exception is a {@link BaseException}, whose messages are written for the caller; a
 * plain exception without a {@link #message()} answers {@value MappedError#DEFAULT_MESSAGE}.
 * </p>
 *
 * <p>
 * The annotation is {@link Inherited}: a subclass answers like its parent unless it carries its own. A mapping the
 * transports cannot carry (a status outside 400 to 599, or a code that is not 1 to 64 letters, digits, {@code _},
 * {@code -}, {@code .} or {@code :}) is ignored, and the failure is answered like any unclassified one with a
 * {@code 500} and no detail.
 * </p>
 *
 * {@snippet :
 *
 * @ErrorMapping(status = 422, code = "no_matching_tracks", message = "No tracks in your library matched this request.")
 * public class NoMatchingTracks extends RuntimeException {}
 * }
 *
 * @author Malcolm Rozé
 * @see    MappedError
 * @since  0.9.0
 */
@Documented
@Inherited
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ErrorMapping {

    /**
     * The HTTP status, from 400 to 599.
     *
     * @return the status.
     */
    int status();

    /**
     * The stable code a client branches on.
     *
     * @return 1 to 64 letters, digits, {@code _}, {@code -}, {@code .} or {@code :}.
     */
    String code();

    /**
     * What the caller is told; empty means the exception's own message for a {@link BaseException} and a fixed generic
     * sentence for any other exception.
     *
     * @return the wording, written for the caller.
     */
    String message() default "";
}
