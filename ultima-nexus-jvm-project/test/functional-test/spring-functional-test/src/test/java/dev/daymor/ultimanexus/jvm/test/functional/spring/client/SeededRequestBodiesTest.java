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

package dev.daymor.ultimanexus.jvm.test.functional.spring.client;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SeededRequestBodiesTest {

    /** The member holding the name. */
    private static final String NAME_MEMBER = "name";

    /** The zone of the second probe row. */
    private static final String NORTH = "north";

    /** The name of the probe row. */
    private static final String NAME = "Sample Name";

    @Test
    void shouldDropTheIdentifierAndTheMembersHoldingNoValue() {

        final Probe row = new Probe(UUID.randomUUID(), NAME, null);

        assertThat(SeededRequestBodies.of(row)).containsOnlyKeys(NAME_MEMBER).containsEntry(NAME_MEMBER, NAME);
    }

    @Test
    void shouldKeepEveryMemberHoldingValuesInDeclarationOrder() {

        final Probe row = new Probe(null, NAME, NORTH);

        assertThat(SeededRequestBodies.of(row)).containsExactly(Map.entry(NAME_MEMBER, NAME), Map.entry("zone", NORTH));
    }

    /**
     * The probe row.
     *
     * @param id   the identifier.
     * @param name the name.
     * @param zone the zone.
     */
    record Probe(UUID id, String name, String zone) {}
}
