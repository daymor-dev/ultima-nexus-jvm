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

package dev.daymor.ultimanexus.jvm.adapter;

import java.io.Serial;

/**
 * Raised when an asynchronous write's input adaptation stops early, so the
 * dispatcher records the stop as the job's failure rather than persisting a
 * model.
 *
 * {@snippet :
 * throw new AsyncAdaptationStoppedException("input rejected");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class AsyncAdaptationStoppedException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception with the stop value's description.
     *
     * @param message the description of the stop value.
     */
    public AsyncAdaptationStoppedException(final String message) {

        super(message);
    }
}
