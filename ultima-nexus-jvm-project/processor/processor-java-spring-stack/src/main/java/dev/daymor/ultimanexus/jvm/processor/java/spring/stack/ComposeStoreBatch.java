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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

/**
 * Renders the batch step of an entity's offline repository.
 *
 * <p>
 * When the client offers a bulk create, a run of queued creates is sent in one request and answered per item. The
 * fragments here are the constructor parameter, the engine wiring, the imports and the step itself; an entity
 * without a bulk create gets none of them and sends its creates one by one.
 * </p>
 *
 * {@snippet :
 *
 * String step = ComposeStoreBatch.push(true);
 *
 * // private suspend fun pushBatch(writes: List<PendingWrite>): List<BatchOutcome> { ... }
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStoreGenerator
 * @since  0.9.0
 */
final class ComposeStoreBatch {

    /** The push of a run of queued creates through the bulk endpoint, emitted when the client offers one. */
    static final String PUSH_TEMPLATE
        = """


              // The creates go in one request, each named by the identity it was queued under, so the answer
              // says which server identity belongs to which of them whatever order it reports them in. A
              // create whose body names a row created here and not yet sent stays behind: that row may be
              // earlier in this very batch, and the server cannot translate a local identity. The batch ends
              // before it and the engine sends it with the next one, by when its dependency has an identity.
              private suspend fun pushBatch(writes: List<PendingWrite>): List<BatchOutcome> {
                  val sendable = ArrayList<PendingWrite>()
                  val bodies = ArrayList<{request}>()
                  for (write in writes) {
                      try {
                          bodies.add(decodeBody(write))
                      } catch (deferred: SyncDeferred) {
                          break
                      }
                      sendable.add(write)
                  }
                  if (sendable.isEmpty()) {
                      return emptyList()
                  }
                  try {
                      val key = batchIdempotencyKey(sendable)
                      val result = client.saveAll(bodies, sendable.map { it.id }, idempotencyKey = key)
                      return result.toBatchOutcomes(sendable) { write, serverId ->
                          serverId?.let { ids.resolve(write.id, it) }
                      }
                  } catch (failure: KmpClientException) {
                      throw SyncInterruption(failure.message, failure)
                  }
              }
          """;

    /** The batch constructor parameter of the full repository. */
    static final String PARAMETER_LINE = "    private val batchSize: Int = DEFAULT_SYNC_BATCH_SIZE,\n";

    /** The engine arguments wiring the batch step. */
    static final String ENGINE_ARGUMENTS = "        pushBatch = ::pushBatch,\n        batchSize = batchSize,\n";

    /** The imports of the batch step. */
    static final String IMPORT_LINES = """
                                       import {store}.BatchOutcome
                                       import {store}.DEFAULT_SYNC_BATCH_SIZE
                                       import {store}.SyncDeferred
                                       import {store}.batchIdempotencyKey
                                       import {store}.toBatchOutcomes
                                       """;

    private ComposeStoreBatch() {

        // Not instantiable
    }

    /**
     * The imports the batch step needs.
     *
     * @param  enabled whether the client offers a bulk create.
     * @return         the import lines, empty when it does not.
     */
    static String imports(final boolean enabled) {

        return GeneratedFragments.onlyIf(enabled, IMPORT_LINES);
    }

    /**
     * The batch-size constructor parameter.
     *
     * @param  enabled whether the client offers a bulk create.
     * @return         the parameter line, empty when it does not.
     */
    static String parameter(final boolean enabled) {

        return GeneratedFragments.onlyIf(enabled, PARAMETER_LINE);
    }

    /**
     * The engine arguments wiring the batch step.
     *
     * @param  enabled whether the client offers a bulk create.
     * @return         the argument lines, empty when it does not.
     */
    static String engineArguments(final boolean enabled) {

        return GeneratedFragments.onlyIf(enabled, ENGINE_ARGUMENTS);
    }

    /**
     * The batch step itself.
     *
     * @param  enabled whether the client offers a bulk create.
     * @return         the function, empty when it does not.
     */
    static String push(final boolean enabled) {

        return GeneratedFragments.onlyIf(enabled, PUSH_TEMPLATE.stripTrailing());
    }
}
