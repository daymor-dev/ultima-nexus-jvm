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
 * Spring Data repository fragment implementing the link output
 * port over a {@code JpaRepository}.
 *
 * <p>
 * The single fragment type
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.data.link.RepositoryLink}
 * extends
 * {@link org.springframework.data.jpa.repository.JpaRepository}
 * and the
 * {@code dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink}
 * application contract, threading {@code save} / {@code deleteById} /
 * {@code existsById} from the underlying repository through to the
 * port's {@code saveLink} / {@code deleteLinkById} /
 * {@code existsLinkById} methods.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.link;

import org.jspecify.annotations.NullMarked;
