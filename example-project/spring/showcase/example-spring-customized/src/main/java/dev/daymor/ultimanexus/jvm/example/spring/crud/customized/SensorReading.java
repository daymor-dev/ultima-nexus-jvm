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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.Serializable;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.annotation.ValueObject;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A reading whose calibration fields are grouped into one value object.
 *
 * <p>
 * The combination this exists to exercise: a field-level {@link ValueObject}
 * grouping <em>and</em> generated DTOs <em>and</em> a domain type that stays
 * flat. It stays flat because the record implements {@link Identifiable}, so
 * the framework binds the record itself to the output ports rather than
 * generating a model from the grouped property list.
 * </p>
 *
 * <p>
 * That is the case where the two ends of a mapper disagree: the entity and the
 * DTOs carry {@code calibration}, the domain still declares the three flat
 * components, and the mapper has to bridge between them in both directions. No
 * other example combines the three — the existing {@code @ValueObject} showcase
 * runs with {@code GenerateDtoMode.NONE}, where no mapper is emitted at all —
 * which is why a mapper that did not compile could ship unnoticed.
 * </p>
 *
 * <p>
 * The declared {@code PATCH_BY_ID} operation is load-bearing for the same
 * reason: a patch surface makes the generated walkers read the domain through
 * its accessors, and a record domain emitted into an entity sub-package is the
 * one shape where those accessors were resolved as bean-style. No other example
 * combines a record domain, a non-{@code SAME} topology, and a patch surface.
 * </p>
 *
 * @param  id        The reading's identifier.
 * @param  sensor    Which sensor produced it.
 * @param  zeroPoint Calibration zero point, grouped.
 * @param  scale     Calibration scale, grouped.
 * @param  precision Calibration precision, grouped.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
@Builder(toBuilder = true)
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.UPDATE_BY_ID, CrudOperation.DELETE_BY_ID,
    CrudOperation.PATCH_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record SensorReading(
    @Nullable UUID id, String sensor, @ValueObject("Calibration") int zeroPoint, @ValueObject("Calibration") int scale,
    @ValueObject("Calibration") int precision) implements Identifiable<UUID>, Serializable {

    /** Serialisation identity. */
    private static final long serialVersionUID = 1L;

    @Override
    public UUID getId() {

        return id;
    }
}
