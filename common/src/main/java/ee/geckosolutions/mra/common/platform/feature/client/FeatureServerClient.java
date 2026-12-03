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
package ee.geckosolutions.mra.common.platform.feature.client;

import java.util.List;
import java.util.Optional;

import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagStateV1Response;

import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@RequiredArgsConstructor
public class FeatureServerClient {

    private static final ParameterizedTypeReference<List<FeatureFlagStateV1Response>> STATES_TYPE = new ParameterizedTypeReference<>() {
    };

    private final RestClient restClient;

    public boolean register(FeatureFlagRegistrationV1Request request) {
        try {
            restClient.post()
                    .uri("/internal/api/v1/feature-flags")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .toBodilessEntity();
            return true;
        } catch (HttpClientErrorException.Conflict e) {
            return false;
        } catch (HttpClientErrorException e) {
            if (isTemporary(e)) {
                throw new FeatureServerUnavailableException(
                        "Failed to register feature flag: %s".formatted(request.getName()),
                        e);
            }

            throw new FeatureFlagRegistrationRejectedException(
                    "Feature server rejected registration of feature flag " + request.getName() + " with " + e.getStatusCode(),
                    e);
        } catch (RestClientException e) {
            throw new FeatureServerUnavailableException("Failed to register feature flag: %s".formatted(request.getName()), e);
        }
    }

    public Optional<States> retrieveStatesIfChanged(String owner, @Nullable String eTag) {
        try {
            ResponseEntity<List<FeatureFlagStateV1Response>> responseEntity = restClient.get()
                    .uri("/internal/api/v1/feature-flags/states?owner={owner}", owner)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(httpHeaders -> {
                        if (eTag != null) {
                            httpHeaders.setIfNoneMatch(eTag);
                        }
                    })
                    .retrieve()
                    .toEntity(STATES_TYPE);

            if (responseEntity.getStatusCode().isSameCodeAs(HttpStatus.NOT_MODIFIED)) {
                return Optional.empty();
            }

            List<FeatureFlagStateV1Response> states = responseEntity.getBody();
            return Optional.of(new States(states == null ? List.of() : states, responseEntity.getHeaders().getETag()));
        } catch (RestClientException e) {
            throw new FeatureServerUnavailableException("Failed to retrieve feature flag states", e);
        }
    }

    private static boolean isTemporary(HttpClientErrorException e) {
        return e.getStatusCode().isSameCodeAs(HttpStatus.REQUEST_TIMEOUT)
                || e.getStatusCode().isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS);
    }

    public record States(List<FeatureFlagStateV1Response> states, @Nullable String eTag) {
    }

}
