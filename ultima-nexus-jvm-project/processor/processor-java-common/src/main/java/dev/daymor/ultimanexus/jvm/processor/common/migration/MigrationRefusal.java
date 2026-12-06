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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

/**
 * A change to an existing table that a generated migration cannot express by adding to it, reported as a
 * compilation error on the entity the table belongs to.
 *
 * {@snippet :
 *
 * MigrationRefusal refusal = new MigrationRefusal("Track", "Entity Track no longer maps column 'rating integer' ...");
 * }
 *
 * @param  entity  the simple name of the entity the table belongs to.
 * @param  message the diagnostic, naming the change and how to resolve it.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
record MigrationRefusal(String entity, String message) {

    /** The entity of a refusal that concerns the lock rather than one entity. */
    static final String LOCK = "";

    /**
     * A refusal that concerns the lock as a whole, such as a table no entity maps any more.
     *
     * @param  message the diagnostic.
     * @return         the refusal, reported on whichever declaration the build registered first.
     */
    static MigrationRefusal ofLock(final String message) {

        return new MigrationRefusal(LOCK, message);
    }
}
