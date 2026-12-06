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

/**
 * Spring Data repository fragment for the business-key (natural-id)
 * lookup.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid.RepositoryFindByBusinessKey}
 * implements the
 * {@link dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindByBusinessKey}
 * application contract by delegating to
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid.NaturalIdExecutorHolder},
 * a static bridge that loads through Hibernate's
 * {@code Session.bySimpleNaturalId(...)} so the read benefits from the
 * natural-id cache rather than always hitting the database as a derived
 * {@code findBy<Key>} method would.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid;

import org.jspecify.annotations.NullMarked;
