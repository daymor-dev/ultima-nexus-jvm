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

package dev.daymor.ultimanexus.jvm.application.contract.account;

/**
 * Tells whether a password is known to be compromised or too common to accept.
 *
 * <p>
 * The module bundles a short list of the most common passwords. An application that holds a breach corpus supplies
 * its own.
 * </p>
 *
 * {@snippet :
 *
 * PasswordBlocklist corpus = candidate -> breachedHashes.contains(sha1(candidate));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@FunctionalInterface
public interface PasswordBlocklist {

    /**
     * Whether a password must be refused.
     *
     * @param  candidate the password exactly as submitted: not trimmed and not case-folded.
     * @return           {@code true} when it must be refused.
     */
    boolean blocks(String candidate);
}
