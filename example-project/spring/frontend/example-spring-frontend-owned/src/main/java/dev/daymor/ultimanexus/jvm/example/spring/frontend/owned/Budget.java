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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.owned;

import java.math.BigDecimal;
import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateFrontend;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A budget line whose amount only an administrator may set.
 *
 * <p>
 * Every user reads budgets and may edit their title, but the amount is a
 * required field only {@code ADMIN} may write. The generated forms show the
 * amount input to an administrator alone, and tell anyone else that they
 * cannot create a budget — naming the field they would need — instead of
 * offering a save that could only fail. A submission carrying the amount from
 * someone without the role is refused on the server, whatever the form
 * showed.
 * </p>
 *
 * <p>
 * The billing account is readable in full by an administrator and masked to its last four characters for everyone
 * else, yet anyone may set it. A user editing a budget is not offered the masked value, so saving another field keeps
 * the stored account; a submission that carries the mask back is refused.
 * </p>
 *
 * {@snippet :
 *
 * Budget budget = new Budget(null, "Travel", new BigDecimal("1200.00"), "1234567890");
 * }
 *
 * @param  id            The unique identifier, server-allocated on create.
 * @param  title         What the budget covers.
 * @param  amount        The allotted amount; only an administrator may set it.
 * @param  accountNumber The billing account, masked for callers that are not administrators.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
@Builder(toBuilder = true)
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateFrontend
@Secured(readRoles = "USER", writeRoles = "USER", fieldAccess = true)
@GenerateTests(profile = @TestProfile(activeProfiles = "test"))
public record Budget(
    @Nullable UUID id, String title, @RestrictedField(roles = "ADMIN", onRead = false) BigDecimal amount,
    @RestrictedField(roles = "ADMIN", onWrite = false, mask = MaskStrategy.LAST_FOUR) @Nullable String accountNumber)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
