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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryFindAllDeleted;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryRestoreById;

/**
 * The repository the processor generates for {@link RestorableMemo}: its restore, its read of a deleted row and its
 * trash listing are native SQL, which Hibernate's tenant filter does not reach, so each confines itself to the
 * current tenant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface RestorableMemoRepository
    extends CrudRepository<RestorableMemo, UUID>, RepositoryRestoreById<UUID, RestorableMemo>,
    RepositoryFindAllDeleted<UUID, RestorableMemo> {

    @Override
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        value = "update restorable_memo set deleted = false where id = ?1 and tenant_id = ?#{requireTenantId()}",
        nativeQuery = true)
    void restoreById(UUID id);

    @Override
    @Query(
        value = "select * from restorable_memo where id = ?1 and deleted = true and tenant_id = ?#{requireTenantId()}",
        nativeQuery = true)
    Optional<RestorableMemo> findByIdIncludingDeleted(UUID id);

    @Override
    @Query(
        value = "select * from restorable_memo where deleted = true and tenant_id = ?#{requireTenantId()}",
        nativeQuery = true)
    List<RestorableMemo> findAllDeleted();
}
