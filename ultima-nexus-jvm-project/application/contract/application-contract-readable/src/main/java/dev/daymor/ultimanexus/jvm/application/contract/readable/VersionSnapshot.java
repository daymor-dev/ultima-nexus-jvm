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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * The freshness coordinates of a persisted resource — its
 * optimistic-lock version and its last-modified timestamp.
 *
 * <p>
 * {@code VersionSnapshot} carries exactly the two values RFC 7232 /
 * RFC 9110 conditional requests evaluate ({@code ETag} from the
 * version, {@code Last-Modified} from the timestamp), decoupled from
 * whichever type holds them. These are persistence-side metadata: the
 * generated JPA entity owns the {@code @Version} column and the
 * {@code @LastModifiedDate} column, while the application-layer domain
 * type deliberately omits them. Loading the snapshot at the
 * persistence boundary lets the conditional-request machinery compare
 * inbound preconditions against the stored resource without forcing
 * the domain type to expose version or audit fields.
 * </p>
 *
 * <p>
 * Either component may be {@code null}: {@code version} is absent for
 * entities without optimistic locking, {@code lastModifiedAt} for
 * entities without auditing. {@link #EMPTY} is the snapshot with both
 * absent — the correct value for a resource that has neither
 * validator.
 * </p>
 *
 * {@snippet :
 *
 * VersionSnapshot snapshot = new VersionSnapshot(3L, Instant.now());
 *
 * boolean fresh = ConditionalRequestSupport.ifNoneMatchPasses(ifNoneMatch, snapshot.version());
 * }
 *
 * @param  version        the optimistic-lock version, or
 *                        {@code null} when the resource is not
 *                        versioned
 * @param  lastModifiedAt the last-modified timestamp, or
 *                        {@code null} when the resource is not
 *                        audited
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record VersionSnapshot(@Nullable Long version, @Nullable Instant lastModifiedAt) {

    /** The snapshot with neither validator present. */
    public static final VersionSnapshot EMPTY = new VersionSnapshot(null, null);
}
