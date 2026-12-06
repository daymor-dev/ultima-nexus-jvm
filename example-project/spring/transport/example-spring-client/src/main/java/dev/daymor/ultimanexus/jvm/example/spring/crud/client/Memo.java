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

package dev.daymor.ultimanexus.jvm.example.spring.crud.client;

import java.util.UUID;

import lombok.Builder;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.GenerateClient;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.annotation.OwnedBy;
import dev.daymor.ultimanexus.jvm.annotation.RestrictedField;
import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * A personal memo, owned by its author and carrying a restricted account number, reached through its typed client.
 *
 * <p>
 * The typed client calls the entity's own REST API with the caller's bearer token, so the server's rules hold through
 * it: every caller holds the same {@code USER} role, yet a caller reads and changes only the memos it owns, and the
 * {@code accountNumber} comes back in full only to an {@code ADMIN} caller and masked to its last four characters to
 * everyone else.
 * </p>
 *
 * {@snippet :
 *
 * MemoClient client = new MemoClient(transport);
 *
 * MemoDto filed = client.save(new MemoDto(null, "Call the carrier", null, "1234567890")); // owned by the caller
 * }
 *
 * @param  id            the identifier, assigned on save.
 * @param  text          the memo's text.
 * @param  owner         the subject owning the memo, stamped from the caller when unset.
 * @param  accountNumber the account the memo refers to, masked for callers that are not {@code ADMIN}.
 * @author               Malcolm Rozé
 * @see                  Consignment
 * @since                0.9.0
 */
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@GenerateStack
@GenerateClient(service = "memo")
@Secured(fieldAccess = true, readRoles = "USER", writeRoles = "USER")
@OwnedBy("owner")
@GenerateTests
@Builder(toBuilder = true)
public record Memo(
    @Nullable UUID id, String text, @Nullable String owner,
    @RestrictedField(roles = "ADMIN", onWrite = false, mask = MaskStrategy.LAST_FOUR) String accountNumber)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
