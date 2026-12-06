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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * The instant and the author a write of an auditable row is stamped with.
 *
 * <p>
 * One mark is taken per write, so the creation and the last-modification columns of a new row carry exactly the same
 * values, and the {@code Last-Modified} the row is later read with is the instant this write recorded.
 * </p>
 *
 * {@snippet :
 *
 * AuditMark mark = new AuditStamp(auditor).mark();
 * entity.toBuilder().lastModifiedAt(mark.at()).lastModifiedBy(mark.by()).build();
 * }
 *
 * @param  at the instant of the write, truncated to the microsecond a timestamp column keeps.
 * @param  by the author the application's auditor resolved, or {@code null} when it names none.
 * @author    Malcolm Rozé
 * @see       AuditStamp
 * @since     0.9.0
 */
public record AuditMark(Instant at, @Nullable String by) {

}
