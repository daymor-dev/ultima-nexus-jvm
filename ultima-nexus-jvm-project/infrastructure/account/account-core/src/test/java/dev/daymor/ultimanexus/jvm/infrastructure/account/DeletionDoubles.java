/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** What the application contributes to a deletion in a test, all journaling into one list. */
final class DeletionDoubles {

    /** What the erasures and listeners did, in order. */
    final List<String> journal = new CopyOnWriteArrayList<>();

    /** The transaction the deletion runs in. */
    final RecordedTransaction transaction = new RecordedTransaction();

    /** The rows the application would erase, recorded. */
    final RecordedErasure erasure = new RecordedErasure(transaction, journal);

    /** The first guard and after hook of the application. */
    final RecordingListener first = new RecordingListener(transaction, "first", journal);

    /** The second guard and after hook of the application. */
    final RecordingListener second = new RecordingListener(transaction, "second", journal);

    AccountDeletionParticipation participation() {

        return new AccountDeletionParticipation(List.of(erasure), List.of(first, second), transaction);
    }
}
