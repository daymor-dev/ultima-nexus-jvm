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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.UUID;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceOwnerClaims;

/**
 * Supplies what the owned bulk services ask of a generated service — the owner
 * accessors, the caller's scope and the narrowed lookup — from an
 * {@link OwnedRowsFixture}, so each test declares only the ports its service
 * writes through.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
interface OwnedFixtureService
    extends ServiceOwnedBulkWrites<UUID, TestIdentifiable<UUID>>, ServiceOwnerClaims<TestIdentifiable<UUID>> {

    /**
     * The table the service reads and writes.
     *
     * @return the fixture table.
     */
    OwnedRowsFixture table();

    @Override
    default OutputPortFindById<UUID, TestIdentifiable<UUID>> getOutputPortFindById() {

        return table().findById();
    }

    @Override
    default @Nullable Object ownerOf(final TestIdentifiable<UUID> model) {

        return model.name();
    }

    @Override
    default TestIdentifiable<UUID> withOwner(final TestIdentifiable<UUID> model, final Object owner) {

        return new TestIdentifiable<>(model.id(), (String) owner);
    }

    @Override
    default OwnershipScope ownershipScope() {

        return table().callerScope();
    }

    @Override
    default String getModelName() {

        return "Note";
    }
}
