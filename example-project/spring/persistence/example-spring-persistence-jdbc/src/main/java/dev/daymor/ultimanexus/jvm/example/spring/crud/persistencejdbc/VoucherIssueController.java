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

package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencejdbc;

import java.net.URI;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The only way a {@link Voucher} is created: a custom endpoint that calls the generated service save.
 *
 * <p>
 * The generated stack exposes no create for a voucher, so issuing goes through this controller, which keeps the
 * generated validation, events and persistence of the save while deciding itself who may issue.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/voucher-issuance {"code": "SPRING-26"} answers 201 with the new voucher id
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("/voucher-issuance")
public class VoucherIssueController {

    /** The generated voucher service whose save is not exposed over HTTP. */
    private final VoucherService voucherService;

    /**
     * Creates the controller.
     *
     * @param voucherService the generated voucher service
     */
    public VoucherIssueController(final VoucherService voucherService) {

        this.voucherService = voucherService;
    }

    /**
     * Issues a voucher through the generated service save.
     *
     * @param  body the request carrying the voucher {@code code}
     * @return      {@code 201} with the location of the new voucher
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> issue(@RequestBody final Map<String, String> body) {

        final VoucherEntity saved = voucherService.save(VoucherEntity.builder().code(body.get("code")).build());

        return ResponseEntity.created(URI.create("/api/vouchers/" + saved.getId())).body(Map.of("id", saved.getId()));
    }
}
