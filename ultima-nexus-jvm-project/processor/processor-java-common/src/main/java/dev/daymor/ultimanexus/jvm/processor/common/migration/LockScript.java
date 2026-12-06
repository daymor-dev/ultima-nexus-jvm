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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One script the migration lock records: its description and what it holds — a table's clauses, or a batch's
 * constraint definitions.
 *
 * {@snippet :
 *
 * LockScript creation = new LockScript("create_track", List.of("id uuid not null", "PRIMARY KEY (id)"));
 * }
 *
 * @param  description the script's description.
 * @param  held        the clauses or constraint definitions, in order.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
record LockScript(String description, List<String> held) {

    /**
     * Creates the script with an order-preserving copy of what it holds.
     *
     * @param description the script's description.
     * @param held        the clauses or constraint definitions, in order.
     */
    LockScript {

        held = Collections.unmodifiableList(new ArrayList<>(held));
    }

    /**
     * What the script holds, as the lock's line writes it.
     *
     * @return the clauses, separated by commas.
     */
    String heldText() {

        return LockClauses.join(held);
    }
}
