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
 * Persists an entity without exposing it over any transport.
 *
 * <p>
 * {@code @GenerateStack} applies a REST input adapter when no input is named,
 * and every other input kind is also a transport — so without this marker an
 * entity cannot be stored by the framework unless it is reachable from
 * somewhere. Not every persisted entity is one a client should reach:
 * credentials, refresh-token families, audit rows, outbox records and
 * idempotency keys are all written by the application itself and belong to no
 * client.
 * </p>
 *
 * <p>
 * The entity, its output port, its repository and its service are generated as
 * usual, on whichever persistence backend applies. No controller, no client and
 * no frontend are generated, and naming this marker alongside an explicit
 * transport is a compile error — the two statements contradict each other, and
 * silently honouring one of them is how an entity ends up exposed by accident.
 * </p>
 *
 * <p>
 * This is stronger than locking the endpoint down with {@code @Secured}. A
 * secured endpoint is still an endpoint: its generated write path still accepts
 * every field the entity declares, which for a credential store means accepting
 * a password hash from a caller. An entity with no transport cannot be reached
 * wrongly because it cannot be reached at all.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistOnly
 * public record Account(@Nullable UUID id, @Unique String username, String passwordHash) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface PersistOnly {

    // A marker: the absence of a transport is the whole statement.
}
