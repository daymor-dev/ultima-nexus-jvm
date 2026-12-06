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

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The trips and legs the tenancy functional tests read straight from the tables, so the tenant a command or a message
 * wrote under is read from the stored rows rather than from the surface that wrote them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TripRows {

    /** The trip the tests create. */
    static final String TRIP = "Kyoto";

    /** The first leg of the trip, in the order sent. */
    static final String FIRST_STOP = "Osaka";

    /** The second leg of the trip, in the order sent. */
    static final String SECOND_STOP = "Nara";

    private TripRows() {

        // Not instantiable
    }

    /**
     * Empties both tables, so one case's rows never answer another's.
     *
     * @param dataSource the application's data source.
     */
    static void clear(final DataSource dataSource) {

        new JdbcTemplate(dataSource).execute("TRUNCATE TABLE leg, trip CASCADE");
    }

    /**
     * Returns the names of the trips stored under a tenant.
     *
     * @param  dataSource the application's data source.
     * @param  tenant     the tenant.
     * @return            the stored trip names.
     */
    static List<String> tripsOf(final DataSource dataSource, final String tenant) {

        return new JdbcTemplate(dataSource).queryForList("SELECT name FROM trip WHERE tenant_id = ?", String.class,
            tenant);
    }

    /**
     * Returns the stops of the legs stored under a tenant, whatever trip they belong to.
     *
     * @param  dataSource the application's data source.
     * @param  tenant     the tenant.
     * @return            the stored stops.
     */
    static List<String> stopsOf(final DataSource dataSource, final String tenant) {

        return new JdbcTemplate(dataSource).queryForList("SELECT stop FROM leg WHERE tenant_id = ? ORDER BY stop",
            String.class, tenant);
    }

    /**
     * Returns how many legs are stored under a tenant that belong to a stored trip of that tenant.
     *
     * @param  dataSource the application's data source.
     * @param  tenant     the tenant.
     * @return            the number of legs joined to their trip.
     */
    static int legsOnTheirTrip(final DataSource dataSource, final String tenant) {

        final Integer count = new JdbcTemplate(dataSource).queryForObject(
            "SELECT count(*) FROM leg l JOIN trip t ON t.id = l.trip_id WHERE l.tenant_id = ? AND t.tenant_id = ?",
            Integer.class, tenant, tenant);

        if (count == null) {

            return 0;
        }
        return count;
    }

    /**
     * Returns the body creating the trip with two legs.
     *
     * @param  trip the trip name.
     * @return      the JSON body.
     */
    static String body(final String trip) {

        return opening(trip) + FIRST_STOP + "\"},{\"stop\":\"" + SECOND_STOP + "\"}]}";
    }

    /**
     * Returns the body creating the trip with a leg that names no stop.
     *
     * @param  trip the trip name.
     * @return      the JSON body.
     */
    static String bodyWithAnIncompleteLeg(final String trip) {

        return opening(trip) + FIRST_STOP + "\"},{}]}";
    }

    private static String opening(final String trip) {

        return "{\"trip\":{\"name\":\"" + trip + "\"},\"legs\":[{\"stop\":\"";
    }
}
