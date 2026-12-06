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
 * How a generated link suite seeds the rows it links.
 *
 * <p>
 * The two values always travel together — the second only means anything
 * when the first is set — so they are one value rather than two
 * parameters threaded side by side.
 * </p>
 *
 * {@snippet :
 *
 * LinkSeedShape shape = new LinkSeedShape(true, "com.example.jooq", false, false);
 * }
 *
 * @param  jooq          whether the rows are seeded through jOOQ rather
 *                       than an {@code EntityManager}.
 * @param  mapSeed       whether a seeded row crosses the entity mapper on its
 *                       way into the store.
 * @param  tablesPackage the package holding the generated {@code Tables}
 *                       class.
 * @param  overHttp      whether the rows are seeded through the running
 *                       application, because the store is reachable no
 *                       other way.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record LinkSeedShape(boolean jooq, String tablesPackage, boolean mapSeed, boolean overHttp) {}
