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

package dev.daymor.ultimanexus.jvm.example.spring.performance;

import java.util.Set;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeReactiveRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.Relationship;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipFeature;
import dev.daymor.ultimanexus.jvm.annotation.RelationshipType;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The instrument a quote prices, proving the reactive stack maps a to-one
 * association.
 *
 * <p>
 * Spring Data R2DBC maps no association of its own, so the framework holds a
 * to-one as the referenced row's id and reads the other side through the
 * generated link surface. This entity is the referenced side of that
 * relationship.
 * </p>
 *
 * {@snippet :
 *
 * Instrument instrument = new Instrument(null, "ACME");
 * }
 *
 * @param  id     The unique identifier.
 * @param  name   The instrument's display name.
 * @param  quotes The quotes pricing this instrument.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
@Builder(toBuilder = true)
@GenerateDto
@GenerateStack
@ExposeReactiveRest
@GenerateTests
public record Instrument(
    @Nullable UUID id, String name,

    @Relationship(type = RelationshipType.ONE_TO_MANY, bidirectional = true, mappedBy = "instrument", generate = {
        RelationshipFeature.FIND, RelationshipFeature.COUNT
    }) @Nullable Set<Quote> quotes) implements Identifiable<UUID>{

}
