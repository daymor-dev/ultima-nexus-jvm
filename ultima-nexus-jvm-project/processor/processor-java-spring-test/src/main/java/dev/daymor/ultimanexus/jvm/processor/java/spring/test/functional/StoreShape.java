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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

/**
 * The store an entity's generated functional test has to reach.
 *
 * <p>
 * The three flags always travel together — each names a different way
 * the same suite reaches its data — so they are one value rather than
 * three parameters threaded side by side.
 * </p>
 *
 * {@snippet :
 *
 * StoreShape shape = new StoreShape(true, false, false);
 * }
 *
 * @param  jooq      whether the entity is persisted through jOOQ.
 * @param  storeFree whether the entity has no relational store to reach
 *                   directly — it is store-free, or seeded over HTTP.
 * @param  reactive  whether the entity is persisted reactively.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record StoreShape(boolean jooq, boolean storeFree, boolean reactive) {}
