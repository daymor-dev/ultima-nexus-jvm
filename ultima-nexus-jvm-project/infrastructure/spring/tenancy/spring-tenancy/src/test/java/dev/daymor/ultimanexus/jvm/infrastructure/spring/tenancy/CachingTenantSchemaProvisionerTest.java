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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CachingTenantSchemaProvisioner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachingTenantSchemaProvisionerTest {

    /** The schema every connection rests on. */
    private static final String DEFAULT_SCHEMA = "public";

    /** One tenant. */
    private static final String ACME = "acme";

    /** The other tenant. */
    private static final String GLOBEX = "globex";

    /** How many threads provision the same tenant at once. */
    private static final int THREADS = 4;

    /** How long the tests wait for their threads, in seconds. */
    private static final int WAIT_SECONDS = 10;

    /** How long a slow application of a schema takes, in milliseconds. */
    private static final int SLOW_APPLICATION_MILLIS = 50;

    /** The schemas the applier was asked for, in order. */
    private final List<String> applied = Collections.synchronizedList(new ArrayList<>());

    @Test
    void shouldApplyTenantOnceHoweverOftenItIsProvisioned() {

        final CachingTenantSchemaProvisioner provisioner
            = new CachingTenantSchemaProvisioner(DEFAULT_SCHEMA, applied::add);

        provisioner.provision(ACME);
        provisioner.provision(ACME);
        provisioner.provision(GLOBEX);

        assertThat(applied).containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldRefuseHostileTenantBeforeAnyStatementRuns() {

        final CachingTenantSchemaProvisioner provisioner
            = new CachingTenantSchemaProvisioner(DEFAULT_SCHEMA, applied::add);

        assertThatThrownBy(() -> provisioner.provision(DEFAULT_SCHEMA)).isInstanceOf(InvalidTenantException.class);
        assertThatThrownBy(() -> provisioner.provision("a; drop schema acme"))
            .isInstanceOf(InvalidTenantException.class);
        assertThat(applied).isEmpty();
    }

    @Test
    void shouldNotRememberFailedApplication() {

        final AtomicInteger attempts = new AtomicInteger();
        final CachingTenantSchemaProvisioner provisioner
            = new CachingTenantSchemaProvisioner(DEFAULT_SCHEMA, schema -> {

                if (attempts.getAndIncrement() == 0) {

                    throw new IllegalStateException("database down");
                }
            });

        assertThatThrownBy(() -> provisioner.provision(ACME)).isInstanceOf(IllegalStateException.class);
        provisioner.provision(ACME);

        assertThat(attempts).hasValue(2);
    }

    @Test
    void shouldApplyTenantOnceWhenThreadsProvisionItAtOnce() {

        final AtomicInteger runs = new AtomicInteger();
        final CachingTenantSchemaProvisioner provisioner
            = new CachingTenantSchemaProvisioner(DEFAULT_SCHEMA, schema -> {

                runs.incrementAndGet();
                sleepBriefly();
            });
        final CountDownLatch start = new CountDownLatch(1);

        try (ExecutorService pool = Executors.newFixedThreadPool(THREADS)) {

            for (int thread = 0; thread < THREADS; thread++) {

                pool.execute(() -> {

                    await(start);
                    provisioner.provision(ACME);
                });
            }
            start.countDown();
        }

        assertThat(runs).hasValue(1);
    }

    private static void await(final CountDownLatch latch) {

        try {

            latch.await(WAIT_SECONDS, TimeUnit.SECONDS);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }

    private static void sleepBriefly() {

        try {

            Thread.sleep(SLOW_APPLICATION_MILLIS);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }
}
