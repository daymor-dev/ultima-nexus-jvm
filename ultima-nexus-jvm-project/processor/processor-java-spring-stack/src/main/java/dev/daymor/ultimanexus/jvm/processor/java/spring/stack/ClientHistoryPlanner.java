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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientOperationKind;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientParameter;
import dev.daymor.ultimanexus.jvm.processor.common.client.ClientPathBase;
import dev.daymor.ultimanexus.jvm.processor.common.history.HistoryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

/**
 * Plans the typed-client methods for an entity's audit trail when
 * {@code @History} publishes it.
 *
 * <p>
 * A config-gated family planner, mirroring {@link ClientExportPlanner}. It
 * appends two read methods a client calls against the generated history
 * endpoints — {@code history(id, page, size)} returning the page of
 * revisions as a plain list, matching the array the controller emits, and
 * {@code historyAt(id, revision)} returning one revision — but only when the
 * entity actually exposes its trail over HTTP. An entity that records a
 * trail without exposing it ({@code @History(exposed = false)}) gets no
 * client method, because there is no endpoint to call.
 * </p>
 *
 * <p>
 * Where the entity is read and replaced over REST it also appends
 * {@code restoreRevision(id, revision)}, which puts the entity back to a
 * recorded revision through its own replace and returns the restored
 * entity.
 * </p>
 *
 * {@snippet :
 *
 * ClientHistoryPlanner.plan(operations, metadata, historyConfig);
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryConfig
 * @since  0.9.0
 */
final class ClientHistoryPlanner {

    /** The restore operation's name. */
    static final String RESTORE_REVISION = "restoreRevision";

    /** The HTTP method a trail read issues. */
    private static final String GET = "GET";

    /** The id path-parameter name. */
    private static final String ID = "id";

    /** The revision path-parameter name. */
    private static final String REVISION = "revision";

    /** The trail-page path template. */
    private static final String HISTORY_PATH = "/{id}/history";

    /** The single-revision path template. */
    private static final String REVISION_PATH = "/{id}/history/{revision}";

    /** The HTTP method a restore issues. */
    private static final String POST = "POST";

    /** The restore path template. */
    private static final String RESTORE_PATH = "/{id}/history/{revision}/restore";

    /** The page query-parameter name. */
    private static final String PAGE = "page";

    /** The size query-parameter name. */
    private static final String SIZE = "size";

    private ClientHistoryPlanner() {

        // Not instantiable
    }

    /**
     * Appends the trail-read methods when the entity publishes its history.
     *
     * @param operations    the accumulating operation list.
     * @param metadata      the entity metadata.
     * @param historyConfig the resolved history configuration.
     */
    static void plan(
        final List<ClientOperationDescriptor> operations, final EntityMetadata metadata,
        final HistoryConfig historyConfig) {

        if (!historyConfig.enabled() || !historyConfig.exposed()) {

            return;
        }
        final TypeName idType = metadata.boxedIdType();
        operations.add(
            new ClientOperationDescriptor("history", GET, HISTORY_PATH, List.of(new ClientParameter(ID, idType, ID)),
                List.of(new ClientParameter(PAGE, ClassName.get(Integer.class), PAGE),
                    new ClientParameter(SIZE, ClassName.get(Integer.class), SIZE)),
                null, ClientClassNames.LIST, ClientClassNames.HISTORY_REVISION_VIEW, ClientOperationKind.EXCHANGE,
                ClientPathBase.ENTITY));
        operations.add(new ClientOperationDescriptor("historyAt", GET, REVISION_PATH,
            List.of(new ClientParameter(ID, idType, ID), new ClientParameter(REVISION, TypeName.LONG, REVISION)),
            List.of(), null, ClientClassNames.HISTORY_REVISION_VIEW, null, ClientOperationKind.EXCHANGE,
            ClientPathBase.ENTITY));

        if (new HistoryRestoreWeave(metadata, historyConfig.strategy()).applies()) {

            operations
                .add(new ClientOperationDescriptor(RESTORE_REVISION, POST, RESTORE_PATH,
                    List.of(new ClientParameter(ID, idType, ID),
                        new ClientParameter(REVISION, TypeName.LONG, REVISION)),
                    List.of(), null, DomainTypes.responseOf(metadata), null, ClientOperationKind.EXCHANGE,
                    ClientPathBase.ENTITY));
        }
    }
}
