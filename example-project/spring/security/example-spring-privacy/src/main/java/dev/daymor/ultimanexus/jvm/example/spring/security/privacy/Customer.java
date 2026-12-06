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

package dev.daymor.ultimanexus.jvm.example.spring.security.privacy;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDto;
import dev.daymor.ultimanexus.jvm.annotation.GenerateDtoMode;
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.GenerateTests;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.PersonalData;
import dev.daymor.ultimanexus.jvm.annotation.Queryable;
import dev.daymor.ultimanexus.jvm.annotation.TestProfile;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Customer entity showcasing the data subject a privacy request names.
 *
 * <p>
 * {@link PersonalData} with {@code subject = true} marks this entity as the
 * person an access or erasure request is about, which publishes
 * {@code GET /privacy/subjects/{id}/export} and
 * {@code POST /privacy/subjects/{id}/erase}. Exactly one entity in an
 * application may be the subject, because a request names one person.
 * </p>
 *
 * <p>
 * The routes refuse by default: the customer can export and erase their own data (their principal
 * identifier is the {@code {id}} in the path), and {@code accessRoles = "ADMIN"} names the one role
 * that may act for another customer. Anyone else is answered {@code 403}, and a caller who is not
 * signed in {@code 401}.
 * </p>
 *
 * <p>
 * Each annotated field declares what an anonymizing erasure writes in its
 * place: the name and email are replaced with fixed literals, while the
 * phone number is cleared to {@code null} — the default when no replacement
 * is given. Anonymizing rather than deleting keeps rows that other records
 * still reference, so an order history stays countable after the person
 * behind it is gone.
 * </p>
 *
 * {@snippet :
 *
 * Customer customer = new Customer(null, "Ada Lovelace", "ada@example.com", "+44 20 7946 0000");
 * }
 *
 * @param  id    The unique identifier.
 * @param  name  The customer's full name — personal data.
 * @param  email The customer's email address — personal data.
 * @param  phone The customer's phone number — personal data, cleared on
 *               erasure.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL, CrudOperation.UPDATE_BY_ID,
    CrudOperation.DELETE_BY_ID
})
@GenerateDto(mode = GenerateDtoMode.SINGLE)
@PersistJpa
@Queryable(filterable = true)
@PersonalData(subject = true, accessRoles = "ADMIN")
@GenerateTests(performance = true, profile = @TestProfile(activeProfiles = "test"))
public record Customer(
    @Nullable UUID id, @PersonalData(anonymizedAs = "REDACTED") String name,
    @PersonalData(anonymizedAs = "redacted@example.invalid") String email, @PersonalData @Nullable String phone)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
