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

package dev.daymor.ultimanexus.jvm.adapter.input.web.account;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/**
 * An answer to a refusal: what the problem body and the headers say.
 *
 * <p>
 * Holds plain values and builds the {@link ProblemDetail} and the {@link HttpHeaders} afresh each time, so nothing
 * mutable is shared between the places that send it.
 * </p>
 *
 * {@snippet :
 *
 * AccountProblem problem = AccountProblems.of(new SignInRefusedException()).orElseThrow();
 * }
 *
 * @param  status    the HTTP status.
 * @param  code      the refusal's code, which is the problem's title.
 * @param  detail    the sentence that says what was refused.
 * @param  challenge the {@code WWW-Authenticate} challenge, or {@code null} for none.
 * @param  reasons   the reasons a request was refused, empty for none.
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record AccountProblem(int status, String code, String detail, @Nullable String challenge, List<String> reasons) {

    /** The extension member listing the reasons a request was refused. */
    public static final String REASONS = "reasons";

    /**
     * Canonical constructor copying the reasons.
     *
     * @param status    the HTTP status.
     * @param code      the code.
     * @param detail    the detail.
     * @param challenge the challenge, or {@code null}.
     * @param reasons   the reasons.
     */
    public AccountProblem {

        reasons = List.copyOf(reasons);
    }

    /**
     * The RFC 9457 body.
     *
     * @return a new problem detail.
     */
    public ProblemDetail body() {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.valueOf(status), detail);
        problem.setTitle(code);

        if (!reasons.isEmpty()) {

            problem.setProperty(REASONS, reasons);
        }
        return problem;
    }

    /**
     * The headers that go with the body.
     *
     * @return new headers.
     */
    public HttpHeaders headers() {

        final HttpHeaders headers = new HttpHeaders();

        if (challenge != null) {

            headers.set(HttpHeaders.WWW_AUTHENTICATE, challenge);
        }
        return headers;
    }
}
