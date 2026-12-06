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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Deletes the parent rows of an entity once every child row that pointed at them is gone, as a scheduled, bounded
 * batch delete.
 *
 * <p>
 * A sign-in session that has lost its last refresh token, a cart whose last line was removed: the parent authorises
 * nothing any more, and nothing else removes it. Place {@code @PurgeChildless} on the parent entity next to
 * {@code @GenerateStack} and name the {@link #children() children} that keep it alive, each as the child entity and
 * the to-one property ({@link Child#via()}) through which it points at the parent. The framework generates a
 * registrar that schedules the purge through the scheduling port, like {@link Expires}: claimed by one instance of a
 * cluster, never overlapping a run still going, retuned by name under
 * {@code ultima-nexus.schedule.tasks.<name>.*}, and started on demand.
 * </p>
 *
 * <p>
 * The purge is safe against the races that deleting a parent has. A new parent is written before its first child, so
 * a parent younger than the {@link #after() grace} is never taken: the parent's {@link #field() creation moment}
 * is therefore required. A parent that gains a child between the purge choosing it and deleting it survives, because
 * the delete repeats the test that no child exists, in the same statement; the foreign key from the child to the
 * parent, which the framework creates, refuses it as well. Each run deletes in batches of {@link #batchSize()}, oldest
 * first, and stops after {@link #maxBatches()} batches, so a long backlog never locks the table. A child table that
 * is a rule of the purge must be indexed on the foreign key, which the framework already does for every to-one
 * property.
 * </p>
 *
 * <p>
 * Like {@link Expires}, the purge works on the tables directly, once per table and across tenants, as the system
 * rather than as a user; it raises no domain events and writes no history. The parent must persist to a relational
 * store and have a single-column key.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @PurgeChildless(
 *     field = "createdAt",
 *     after = "PT1H",
 *     children = @PurgeChildless.Child(type = RefreshToken.class, via = "session"))
 * public record SignInSession(@Nullable UUID id, String subject, @Indexed Instant createdAt) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Expires
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface PurgeChildless {

    /**
     * The children that keep a parent alive. The parent is deleted only when none of them has a row pointing at it.
     *
     * @return at least one child.
     */
    Child[] children();

    /**
     * The record component of the parent holding the moment it was written. It must be an {@code Instant},
     * {@code OffsetDateTime}, {@code LocalDateTime} or {@code LocalDate} and carry {@link Indexed}.
     *
     * @return the name of the temporal component.
     */
    String field();

    /**
     * How old a parent must be before it can be deleted, as an ISO-8601 duration: the grace in which its first
     * child may still be written. Must not be zero or negative.
     *
     * @return the grace.
     */
    String after() default "PT1H";

    /**
     * The logical schedule name the purge is registered under and retuned by. Empty derives
     * {@code <entity-in-kebab-case>-childless}.
     *
     * @return the schedule name.
     */
    String name() default "";

    /**
     * The cron expression the purge fires on, in Spring's six-field form. The default is the top of every hour.
     *
     * @return the cron expression.
     */
    String cron() default "0 0 * * * *";

    /**
     * The time zone the {@link #cron()} expression is evaluated in. Empty uses the server's zone.
     *
     * @return the time-zone id.
     */
    String zone() default "";

    /**
     * The most rows one delete statement removes, between 1 and 10000.
     *
     * @return the batch size.
     */
    int batchSize() default 1_000;

    /**
     * The most delete statements one run issues, between 1 and 10000.
     *
     * @return the batch count.
     */
    int maxBatches() default 100;

    /**
     * One child entity that keeps a parent alive, and the to-one property through which it points at it.
     *
     * {@snippet :
     *
     * @PurgeChildless.Child(type = RefreshToken.class, via = "session")
     * }
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Target({})
    @Retention(RetentionPolicy.CLASS)
    @interface Child {

        /**
         * The child entity, a {@code @GenerateStack} entity persisted to a relational store.
         *
         * @return the child entity class.
         */
        Class<?> type();

        /**
         * The to-one property of the child that points at the parent entity.
         *
         * @return the name of the child's property of the parent's type.
         */
        String via();
    }
}
