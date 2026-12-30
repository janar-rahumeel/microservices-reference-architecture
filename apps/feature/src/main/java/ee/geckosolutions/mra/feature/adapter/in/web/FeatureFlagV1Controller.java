/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Copyright (C) 2026-present Gecko Solutions OÜ
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package ee.geckosolutions.mra.feature.adapter.in.web;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagStateV1Response;
import ee.geckosolutions.mra.common.platform.observation.Adapter;
import ee.geckosolutions.mra.common.platform.observation.AdapterDirection;
import ee.geckosolutions.mra.common.platform.observation.AdapterType;
import ee.geckosolutions.mra.common.platform.observation.BoundedContext;
import ee.geckosolutions.mra.common.platform.web.ErrorResponseV2Api;
import ee.geckosolutions.mra.feature.application.FeatureFlagService;
import ee.geckosolutions.mra.feature.domain.model.FeatureFlag;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.util.UriComponentsBuilder;

@Slf4j
@Adapter(direction = AdapterDirection.IN, type = AdapterType.REST, boundedContext = BoundedContext.FEATURE)
@RequestMapping("/internal/api/v1/feature-flags")
@ErrorResponseV2Api
@RequiredArgsConstructor
public class FeatureFlagV1Controller {

    private final FeatureFlagService featureFlagService;

    @GetMapping(path = "/states", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<List<FeatureFlagStateV1Response>> getStates(
            @RequestParam @NotBlank String owner,
            @RequestHeader(name = HttpHeaders.IF_NONE_MATCH, required = false) @Nullable String ifNoneMatch) {
        List<FeatureFlagStateV1Response> featureFlagStateV1Response = featureFlagService.getByOwner(owner)
                .stream()
                .map(FeatureFlagV1Controller::toResponse)
                .toList();
        String eTag = eTag(featureFlagStateV1Response);

        if (eTag.equals(ifNoneMatch)) {
            return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(eTag).build();
        }

        return ResponseEntity.ok().eTag(eTag).body(featureFlagStateV1Response);
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> register(@Valid @RequestBody FeatureFlagRegistrationV1Request request) {
        String name = request.getName();
        String owner = request.getOwner();

        return switch (featureFlagService.register(name, owner, request.getLabel(), request.isDefaultEnabled())) {
        case CREATED -> {
            log.info("Registered feature flag {} of {}", name, owner);
            URI location = UriComponentsBuilder.fromPath("/internal/api/v1/feature-flags/{name}").build(name);
            yield ResponseEntity.created(location).build();
        }
        case ALREADY_REGISTERED -> ResponseEntity.status(HttpStatus.CONFLICT).build();
        };
    }

    private static FeatureFlagStateV1Response toResponse(FeatureFlag featureFlag) {
        return FeatureFlagStateV1Response.builder()
                .name(featureFlag.getName())
                .enabled(featureFlag.isEnabled())
                .strategyId(featureFlag.getStrategyId())
                .parameters(featureFlag.getStrategyParameters())
                .build();
    }

    private static String eTag(List<FeatureFlagStateV1Response> states) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(states.toString().getBytes(StandardCharsets.UTF_8));
            return "\"" + HexFormat.of().formatHex(digest) + "\"";
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

}
