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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.support.MessageBuilder;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Functional test interface for the message-driven <em>link</em> / <em>unlink</em>
 * commands on a many-to-many association — the broker-neutral peer of
 * {@code PUT /{id}/{targets}/{targetId}} and its {@code DELETE}.
 *
 * <p>
 * A message-driven entity with a link-only {@code @Relationship} generates a
 * {@code {entity}{Targets}Link} and a {@code {entity}{Targets}Unlink} consumer
 * for <em>each</em> such association. This suite walks every link the generator
 * supplies and drives its whole lifecycle over messaging: it seeds the owner and
 * the target rows over their save commands, sends a link command — the owner id
 * in the message id and the target id in the payload — asserts the join row
 * exists, then sends the unlink command and asserts it is gone. Each stage is
 * asserted against the join table directly because the entity has no read
 * endpoint.
 * </p>
 *
 * {@snippet :
 * class DriverCrewMessagingFT implements FTMessagingLinkTest {
 *
 *     @Override
 *     public List<MessagingLinkInvocation> messagingLinkInvocations() {
 *
 *         return List.of(new MessagingLinkInvocation(
 *             "LoadingTeamsLink", "LoadingTeamsUnlink", new MessagingLinkInvocation.Target("loadingTeam",
 *                 "LoadingTeamEntity", "loading_team", "{\"name\":\"Sample Name\"}"),
 *             "driver_crew_loading_team", "driver_crew_id", "loading_team_id"));
 *     }
 *
 *     // ... the MessagingTestHarness accessors, supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    MessagingTestHarness
 * @since  0.9.0
 */
public interface FTMessagingLinkTest extends MessagingTestHarness {

    /** The save consumer operation suffix a row is seeded through. */
    String SAVE_OPERATION = "Save";

    /** The maximum wait for a consumer to process a message. */
    Duration MESSAGING_LINK_TIMEOUT = Duration.ofSeconds(15);

    /**
     * Returns every link association to exercise, each carrying its link / unlink
     * consumer operation suffixes, the target's own messaging surface, and the
     * join table with its two foreign-key columns.
     *
     * @return the link invocations; never empty when this suite is mixed in
     */
    List<MessagingLinkInvocation> messagingLinkInvocations();

    /**
     * Seeds the owner and target of every generated link association, links them
     * over messaging, then unlinks them.
     */
    @Test
    @DisplayName("Each link command inserts its join row and each unlink command removes it")
    default void shouldLinkThenUnlinkOverMessaging() {

        for (final MessagingLinkInvocation invocation: messagingLinkInvocations()) {

            assertLinkLifecycle(invocation);
        }
    }

    private void assertLinkLifecycle(final MessagingLinkInvocation invocation) {

        clearLinkTables(invocation);
        sendMessage(EventType.CREATED, SAVE_OPERATION, "", getSavePayload());
        sendTargetSave(invocation.target());

        Awaitility.await()
            .atMost(MESSAGING_LINK_TIMEOUT)
            .until(() -> firstId() != null && targetId(invocation.target()) != null);
        final String ownerId = firstId();
        final String targetId = targetId(invocation.target());

        sendMessage(EventType.UPDATED, invocation.linkSuffix(), ownerId, targetId);
        Awaitility.await().atMost(MESSAGING_LINK_TIMEOUT).until(() -> linkCount(invocation, ownerId, targetId) == 1L);

        sendMessage(EventType.UPDATED, invocation.unlinkSuffix(), ownerId, targetId);
        Awaitility.await().atMost(MESSAGING_LINK_TIMEOUT).until(() -> linkCount(invocation, ownerId, targetId) == 0L);

        Assertions.assertTrue(linkCount(invocation, ownerId, targetId) == 0L,
            () -> "the " + invocation.unlinkSuffix() + " command should remove the join row");
    }

    private void sendTargetSave(final MessagingLinkInvocation.Target target) {

        final String destination = target.consumerPrefix() + SAVE_OPERATION + "-in-0";
        final EventMessage message = new EventMessage(EventType.CREATED, target.entityType(), "", target.savePayload(),
            Instant.now(), getMessageTenant());
        getInput().send(MessageBuilder.withPayload(message).build(), destination);
    }

    private String targetId(final MessagingLinkInvocation.Target target) {

        return jdbc().query(SELECT_ID_FROM + target.tableName() + " ORDER BY id LIMIT 1", resultSet -> {

            if (resultSet.next()) {

                return resultSet.getString(1);
            }
            return null;
        });
    }

    private long linkCount(final MessagingLinkInvocation invocation, final String ownerId, final String targetId) {

        final Long count = jdbc().queryForObject("SELECT count(*) FROM "
            + invocation.joinTable()
            + " WHERE "
            + invocation.ownerColumn()
            + " = ?::uuid AND "
            + invocation.targetColumn()
            + " = ?::uuid", Long.class, ownerId, targetId);

        if (count == null) {

            return 0L;
        }
        return count;
    }

    private void clearLinkTables(final MessagingLinkInvocation invocation) {

        clearTable();
        jdbc().execute("TRUNCATE TABLE " + invocation.target().tableName() + " CASCADE");
    }

    /**
     * A single message-driven link association to exercise.
     *
     * @param  linkSuffix   the link consumer operation suffix (for example
     *                      {@code "LoadingTeamsLink"})
     * @param  unlinkSuffix the unlink consumer operation suffix
     * @param  target       the association target's own messaging surface
     * @param  joinTable    the association's join table
     * @param  ownerColumn  the owner foreign-key column in the join table
     * @param  targetColumn the target foreign-key column in the join table
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    record MessagingLinkInvocation(
        String linkSuffix, String unlinkSuffix, Target target, String joinTable, String ownerColumn,
        String targetColumn) {

        /**
         * The association target's own messaging surface, used to seed the row the
         * link points at.
         *
         * @param  consumerPrefix the target's consumer bean-name prefix
         * @param  entityType     the target's entity-type discriminator
         * @param  tableName      the target's table name
         * @param  savePayload    a valid save payload for the target
         * @author                Malcolm Rozé
         * @since                 0.9.0
         */
        public record Target(String consumerPrefix, String entityType, String tableName, String savePayload) {

        }
    }
}
