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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliCommandRegistrar;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.UltimaNexusCli;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a command creates a trip together with its legs in one go and within the one tenant it names, and that a
 * leg refused by a check stores neither the trip nor the legs before it.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class TripCliTenantFT {

    /** The exit code a successful command returns. */
    private static final int SUCCESS = 0;

    /** The tenant the commands act for. */
    private static final String ACME = "acme";

    /** The tenant that must see nothing of the first tenant's trip. */
    private static final String GLOBEX = "globex";

    /** Resolves the generated commands through the context. */
    @Autowired
    private CommandLine.IFactory commandFactory;

    /** The context the generated command groups are collected from. */
    @Autowired
    private ApplicationContext applicationContext;

    /** The store the outcome is read from. */
    @Autowired
    private DataSource dataSource;

    @BeforeEach
    void clearTrips() {

        TripRows.clear(dataSource);
    }

    @Test
    void shouldStoreTheTripWithItsLegsUnderTheTenantTheCommandNames() {

        final int exit = run(TripRows.body(TripRows.TRIP), ACME);

        assertThat(exit).isEqualTo(SUCCESS);
        assertThat(TripRows.tripsOf(dataSource, ACME)).containsExactly(TripRows.TRIP);
        assertThat(TripRows.stopsOf(dataSource, ACME)).containsExactly(TripRows.SECOND_STOP, TripRows.FIRST_STOP);
        assertThat(TripRows.legsOnTheirTrip(dataSource, ACME)).isEqualTo(2);
        assertThat(TripRows.tripsOf(dataSource, GLOBEX)).isEmpty();
        assertThat(TripRows.stopsOf(dataSource, GLOBEX)).isEmpty();
    }

    @Test
    void shouldStoreNothingWhenOneLegIsRefused() {

        final int exit = run(TripRows.bodyWithAnIncompleteLeg(TripRows.TRIP), ACME);

        assertThat(exit).isNotEqualTo(SUCCESS);
        assertThat(TripRows.tripsOf(dataSource, ACME)).isEmpty();
        assertThat(TripRows.stopsOf(dataSource, ACME)).isEmpty();
    }

    private int run(final String body, final String tenant) {

        final List<Object> commandGroups = applicationContext.getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();

        return new CliCommandRegistrar(commandFactory, commandGroups).build()
            .execute("leg", "create-trip-with-legs", "--body", body, "--tenant", tenant);
    }
}
