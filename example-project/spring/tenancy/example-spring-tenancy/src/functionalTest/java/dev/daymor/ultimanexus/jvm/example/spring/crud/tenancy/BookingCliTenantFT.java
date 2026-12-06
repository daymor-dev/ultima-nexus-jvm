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
 * Proves a command acts within the one tenant it names: {@code --tenant} binds the tenant for the whole command, so
 * the booking is stored under it and under no other.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest
@Import(PostgresContainerTestConfig.class)
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class BookingCliTenantFT {

    /** The exit code a successful command returns. */
    private static final int SUCCESS = 0;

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
    void clearBookings() {

        BookingRows.clear(dataSource);
    }

    @Test
    void shouldStoreTheBookingUnderTheTenantTheCommandNames() {

        final int acme = save(BookingRows.ACME_GUEST, BookingRows.ACME);
        final int globex = save(BookingRows.GLOBEX_GUEST, BookingRows.GLOBEX);

        assertThat(acme).isEqualTo(SUCCESS);
        assertThat(globex).isEqualTo(SUCCESS);
        assertThat(BookingRows.guestsOf(dataSource, BookingRows.ACME)).containsExactly(BookingRows.ACME_GUEST);
        assertThat(BookingRows.guestsOf(dataSource, BookingRows.GLOBEX)).containsExactly(BookingRows.GLOBEX_GUEST);
    }

    private int save(final String guest, final String tenant) {

        final List<Object> commandGroups = applicationContext.getBeansWithAnnotation(CommandLine.Command.class)
            .values()
            .stream()
            .filter(bean -> !(bean instanceof UltimaNexusCli))
            .toList();

        return new CliCommandRegistrar(commandFactory, commandGroups).build()
            .execute("booking", "save", "--body", "{\"guest\":\"" + guest + "\"}", "--tenant", tenant);
    }
}
