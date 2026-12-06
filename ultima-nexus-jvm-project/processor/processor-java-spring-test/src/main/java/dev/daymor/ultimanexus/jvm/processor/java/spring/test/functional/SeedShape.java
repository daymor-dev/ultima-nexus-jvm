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
 * How the generated functional test puts a row in front of itself.
 *
 * {@snippet :
 *
 * SeedShape seed = new SeedShape(false, false, true);
 * }
 *
 * @param  storeFree      whether the entity persists nothing, so seeding
 *                        means naming an id rather than storing a row.
 * @param  seededOverHttp whether the store is only reachable through the
 *                        application, so the seed is a POST.
 * @param  mapSeed        whether the seed crosses the entity mapper on
 *                        its way to a domain-typed output port.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record SeedShape(boolean storeFree, boolean seededOverHttp, boolean mapSeed) {}
