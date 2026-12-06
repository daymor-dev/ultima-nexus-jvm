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

package dev.daymor.ultimanexus.jvm.test.functional.spring.account;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Hands out the names of the accounts the journeys create, so no two runs or journeys meet.
 *
 * {@snippet :
 *
 * String name = JourneyNames.next();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JourneyNames {

    /** Makes every name of a run different. */
    private static final AtomicLong SEQUENCE = new AtomicLong(System.nanoTime());

    private JourneyNames() {

        // Not instantiable
    }

    /**
     * The next name.
     *
     * @return a short lowercase name.
     */
    static String next() {

        return "user" + Long.toString(SEQUENCE.incrementAndGet(), Character.MAX_RADIX);
    }
}
