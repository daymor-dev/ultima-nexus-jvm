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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.List;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The bookings the tenancy functional tests file and read straight from the table, so the tenant a surface wrote
 * under is read from the stored row rather than from the surface that wrote it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class BookingRows {

    /** The tenant the tests act for first. */
    static final String ACME = "acme";

    /** The tenant that must never see the first tenant's bookings. */
    static final String GLOBEX = "globex";

    /** The guest of the first tenant's booking. */
    static final String ACME_GUEST = "Acme Guest";

    /** The guest of the second tenant's booking. */
    static final String GLOBEX_GUEST = "Globex Guest";

    /** The tenant header the runtime resolves the active tenant from. */
    static final String TENANT_HEADER = "X-Tenant-Id";

    /** The table the bookings are stored in. */
    private static final String TABLE = "booking";

    private BookingRows() {

        // Not instantiable
    }

    /**
     * Empties the booking table, so one case's rows never answer another's.
     *
     * @param dataSource the application's data source.
     */
    static void clear(final DataSource dataSource) {

        new JdbcTemplate(dataSource).execute("TRUNCATE TABLE " + TABLE + " CASCADE");
    }

    /**
     * Returns the guests stored under a tenant.
     *
     * @param  dataSource the application's data source.
     * @param  tenant     the tenant.
     * @return            the stored guests.
     */
    static List<String> guestsOf(final DataSource dataSource, final String tenant) {

        return new JdbcTemplate(dataSource).queryForList("SELECT guest FROM " + TABLE + " WHERE tenant_id = ?",
            String.class, tenant);
    }

    /**
     * Counts every stored booking, whatever tenant it was written under, a missing or blank one included.
     *
     * @param  dataSource the application's data source.
     * @return            the number of stored bookings.
     */
    static long countAll(final DataSource dataSource) {

        return new JdbcTemplate(dataSource).queryForList("SELECT id FROM " + TABLE).size();
    }

    /**
     * Stores a booking under a tenant straight into the table.
     *
     * @param  dataSource the application's data source.
     * @param  tenant     the tenant.
     * @param  guest      the guest.
     * @return            the stored booking's identifier.
     */
    static UUID seed(final DataSource dataSource, final String tenant, final String guest) {

        final UUID id = UUID.randomUUID();

        new JdbcTemplate(dataSource).update("INSERT INTO " + TABLE + " (id, guest, tenant_id) VALUES (?, ?, ?)", id,
            guest, tenant);
        return id;
    }
}
