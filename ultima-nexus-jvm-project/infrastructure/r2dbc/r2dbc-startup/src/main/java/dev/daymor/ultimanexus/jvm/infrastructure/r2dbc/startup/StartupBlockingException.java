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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup;

/**
 * Startup could not finish a step that waits on the database: the database did
 * not answer within the startup timeout, or answered with a failure.
 *
 * <p>
 * The message names what was being initialised, the database without
 * credentials, and, for a timeout, the property that raises the limit.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     StartupBlocking.defaults().await("the job schema", work);
 * } catch (StartupBlockingException failure) {
 *
 *     log.error(failure.getMessage());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    StartupBlocking
 * @since  0.9.0
 */
public class StartupBlockingException extends IllegalStateException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the failure.
     *
     * @param message the actionable description.
     */
    public StartupBlockingException(final String message) {

        super(message);
    }

    /**
     * Creates the failure with the error that caused it.
     *
     * @param message the actionable description.
     * @param cause   the underlying error.
     */
    public StartupBlockingException(final String message, final Throwable cause) {

        super(message, cause);
    }
}
