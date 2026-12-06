/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Duration;
import java.util.Locale;
import java.util.Objects;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientMethod;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientRequest;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;

/**
 * The typed client that follows a run, over whatever {@link ClientTransport} the application uses.
 *
 * <p>
 * It calls {@code GET <adminPath>/<group>/{name}/runs/{id}} for the {@link RunRef} a start route answered: the group
 * is {@code schedules}, {@code enrichment} or {@code embeddings} by the kind of run. The route is the operator's: a
 * caller without the role is answered {@code 403}, an unknown, expired or foreign run {@code 404}, and the transport
 * throws its {@code ClientException}. {@link #await(RunRef, Duration, Duration)} polls until the run ends or the time
 * is spent, never longer.
 * </p>
 *
 * {@snippet :
 *
 * RunProgressClient client = new RunProgressClient(transport, "api");
 *
 * RunReport report = client.await(run, Duration.ofSeconds(2), Duration.ofMinutes(2));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RunProgressClient {

    /** The admin path of a server that does not configure {@code ultima-nexus.admin.path}. */
    public static final String DEFAULT_ADMIN_PATH = "/admin";

    /** The fastest the client polls, so a loop never floods the server. */
    private static final Duration FASTEST = Duration.ofMillis(200);

    /** The transport the request goes through. */
    private final ClientTransport transport;

    /** The logical service the transport resolves to a base URL. */
    private final String service;

    /** The server's admin path. */
    private final String adminPath;

    /**
     * Creates the client for a server on the default admin path.
     *
     * @param clientTransport the transport.
     * @param serviceName     the logical service the transport resolves to the server's base URL.
     */
    public RunProgressClient(final ClientTransport clientTransport, final String serviceName) {

        this(clientTransport, serviceName, DEFAULT_ADMIN_PATH);
    }

    /**
     * Creates the client.
     *
     * @param clientTransport the transport.
     * @param serviceName     the logical service the transport resolves to the server's base URL.
     * @param path            the server's {@code ultima-nexus.admin.path}, starting with a slash.
     */
    public RunProgressClient(final ClientTransport clientTransport, final String serviceName, final String path) {

        this.transport = Objects.requireNonNull(clientTransport, "transport");
        this.service = Objects.requireNonNull(serviceName, "service");
        this.adminPath = Objects.requireNonNull(path, "adminPath");
    }

    /**
     * Reads where a run stands now.
     *
     * {@snippet :
     *
     * RunReport report = client.read(run);
     * }
     *
     * @param  run the run a start route answered.
     * @return     the report.
     */
    public RunReport read(final RunRef run) {

        Objects.requireNonNull(run, "run");
        final ClientRequest call = ClientRequest
            .builder(ClientMethod.GET, service, adminPath + "/" + groupOf(run.kind()) + "/{name}/runs/{id}")
            .pathVariable("name", run.name())
            .pathVariable("id", run.id())
            .responseType(RunReport.class)
            .build();

        return RunReport.class
            .cast(Objects.requireNonNull(transport.send(call).body(), "The server answered no body."));
    }

    /**
     * Follows a run until it ends or the time is spent.
     *
     * <p>
     * Asks every {@code every} (never faster than 200 ms) and stops at the first terminal state; a run still going
     * when {@code atMost} has passed answers its last report, so the caller decides what an unfinished run means.
     * The calling thread is blocked meanwhile and an interrupt ends the wait at once, restoring the flag.
     * </p>
     *
     * {@snippet :
     *
     * RunReport last = client.await(run, Duration.ofSeconds(2), Duration.ofMinutes(2));
     * }
     *
     * @param  run    the run to follow.
     * @param  every  how long to wait between two reads.
     * @param  atMost the longest to follow it.
     * @return        the first report of an ended run, or the last one read.
     */
    public RunReport await(final RunRef run, final Duration every, final Duration atMost) {

        final long pause = Math.max(every.toMillis(), FASTEST.toMillis());
        final long deadline = System.nanoTime() + atMost.toNanos();
        RunReport report = read(run);

        while (!report.state().isTerminal() && System.nanoTime() + Duration.ofMillis(pause).toNanos() < deadline) {

            try {

                Thread.sleep(pause);
            } catch (final InterruptedException interrupted) {

                Thread.currentThread().interrupt();
                return report;
            }
            report = read(run);
        }
        return report;
    }

    private static String groupOf(final String kind) {

        return switch (kind.toUpperCase(Locale.ROOT)) {

            case RunHandle.ENRICHMENT -> "enrichment";
            case RunHandle.EMBEDDING -> "embeddings";
            case RunHandle.SCHEDULE -> "schedules";
            default -> throw new IllegalArgumentException("Unknown kind of run: " + kind);
        };
    }
}
