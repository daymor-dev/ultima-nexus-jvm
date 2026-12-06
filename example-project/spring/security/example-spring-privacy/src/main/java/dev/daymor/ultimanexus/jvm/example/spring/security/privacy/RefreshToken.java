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
import dev.daymor.ultimanexus.jvm.annotation.GenerateStack;
import dev.daymor.ultimanexus.jvm.annotation.Indexed;
import dev.daymor.ultimanexus.jvm.annotation.PersistJpa;
import dev.daymor.ultimanexus.jvm.annotation.PersonalData;
import dev.daymor.ultimanexus.jvm.annotation.SubjectId;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Refresh-token entity showcasing a table that references the data subject by a plain identifier.
 *
 * <p>
 * A token table is usually keyed by the account's identifier alone: it has no relationship to the
 * customer to declare, and one would only add a join the application never uses. {@link SubjectId}
 * marks the column that holds the customer's identifier, and that is enough for the entity to join
 * the customer's graph exactly as an order does — an access export includes its rows and an erasure
 * clears them. Without the marker the build would fail, because personal data that no path reaches
 * is data an erasure leaves behind. The column is indexed because both rights look rows up by it.
 * </p>
 *
 * {@snippet :
 *
 * RefreshToken token = new RefreshToken(null, customerId, "Pixel 9");
 * }
 *
 * @param  id         The unique identifier.
 * @param  customerId The identifier of the customer the token was issued to — the data subject's key.
 * @param  deviceName The device the token was issued to — personal data, cleared on erasure.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
@GenerateStack(operations = {
    CrudOperation.SAVE, CrudOperation.FIND_BY_ID, CrudOperation.DELETE_BY_ID
})
@PersistJpa
public record RefreshToken(
    @Nullable UUID id, @SubjectId @Indexed UUID customerId, @PersonalData(anonymizedAs = "unknown") String deviceName)
    implements Identifiable<UUID> {

    @Override
    @Nullable
    public UUID getId() {

        return id;
    }
}
