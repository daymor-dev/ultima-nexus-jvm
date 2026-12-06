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

package dev.daymor.ultimanexus.jvm.example.spring.crud.restrictedfield;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ExposeCli;
import dev.daymor.ultimanexus.jvm.annotation.ExposeMessaging;
import dev.daymor.ultimanexus.jvm.annotation.ExposeRest;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A remark on a payroll line, patched one column at a time over REST, the command line and broker messages.
 *
 * <p>
 * A patch names only the fields it changes, so it is not held to the constraints of a whole model: the required
 * {@code summary} may be left out of a patch that sets {@code flagged}, over every surface, and the stored summary
 * is kept. A restricted field a patch does carry is still refused unless the acting principal holds the role: the
 * command line and the broker act as the principal configured for them, who does not hold {@code ADMIN}, so a patch
 * naming {@code ruling} is refused there and nothing is written.
 * </p>
 *
 * {@snippet :
 *
 * // remark patch <id> --body '{"flagged":true}' sets the flag and keeps the summary
 * }
 *
 * @param  id      the identifier, assigned on save.
 * @param  summary the remark text (required).
 * @param  flagged whether the remark needs attention; {@code null} means not.
 * @param  ruling  the decision recorded against the remark - written only by {@code ADMIN}.
 * @author         Malcolm Rozé
 * @see            Payroll
 * @since          0.9.0
 */
@Builder(toBuilder = true)
@ExposeRest
@ExposeMessaging
@ExposeCli(command = "remark")
@GenerateStack
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@Secured(fieldAccess = true)
public record Remark(
    @Nullable UUID id, @NotBlank String summary, @Nullable Boolean flagged,
    @RestrictedField(roles = "ADMIN", onRead = false) @Nullable String ruling) implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
