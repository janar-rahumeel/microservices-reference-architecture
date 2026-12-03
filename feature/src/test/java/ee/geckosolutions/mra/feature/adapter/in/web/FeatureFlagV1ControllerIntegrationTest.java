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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagStateV1Response;
import ee.geckosolutions.mra.common.platform.web.dto.ErrorResponseV2;
import ee.geckosolutions.mra.common.platform.web.dto.FieldErrorV2;
import ee.geckosolutions.mra.common.test.TestUtil;
import ee.geckosolutions.mra.feature.config.persistence.SecurityContextAuditorAware;
import ee.geckosolutions.mra.feature.test.AbstractWebIntegrationTest;
import ee.geckosolutions.mra.feature.test.FeatureAudit;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.util.UriComponentsBuilder;
import org.togglz.core.activation.UsernameActivationStrategy;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.metadata.FeatureGroup;
import org.togglz.core.metadata.FeatureMetaData;
import org.togglz.core.repository.FeatureState;
import org.togglz.core.util.NamedFeature;

class FeatureFlagV1ControllerIntegrationTest extends AbstractWebIntegrationTest {

    private static final ParameterizedTypeReference<List<FeatureFlagStateV1Response>> STATES_TYPE = new ParameterizedTypeReference<>() {
    };

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private FeatureManager featureManager;

    @Test
    void testThatApiRequiresServerCredentials() {
        // given
        // when
        ResponseEntity<String> anonymousResponseEntity = testRestTemplate.exchange(
                "/internal/api/v1/feature-flags/states?owner=core",
                HttpMethod.GET,
                TestUtil.jsonHttpEntity(),
                String.class);
        ResponseEntity<String> invalidCredentialsResponseEntity = testRestTemplate.withBasicAuth(SERVER_USERNAME, "invalid")
                .exchange(
                        "/internal/api/v1/feature-flags/states?owner=core",
                        HttpMethod.GET,
                        TestUtil.jsonHttpEntity(),
                        String.class);

        // then
        assertThat(anonymousResponseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(invalidCredentialsResponseEntity.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void testThatStatesAreFilteredByOwner() {
        // given
        String owner = newOwner();
        String name = registerFlag(owner);
        String otherOwner = newOwner();
        String otherName = registerFlag(otherOwner);

        // when
        ResponseEntity<List<FeatureFlagStateV1Response>> responseEntity = getStates(owner, null);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getETag()).isNotBlank();
        assertThat(responseEntity.getBody())
                .containsExactly(FeatureFlagStateV1Response.builder().name(name).enabled(false).build());
        assertThat(getStates(otherOwner, null).getBody())
                .containsExactly(FeatureFlagStateV1Response.builder().name(otherName).enabled(false).build());
    }

    @Test
    void testThatStatesReturnBadRequestForMissingOrBlankOwner() {
        // given
        // when
        ResponseEntity<ErrorResponseV2> missingOwnerResponseEntity = testRestTemplate
                .withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        "/internal/api/v1/feature-flags/states",
                        HttpMethod.GET,
                        TestUtil.jsonHttpEntity(),
                        ErrorResponseV2.class);
        ResponseEntity<ErrorResponseV2> blankOwnerResponseEntity = testRestTemplate
                .withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        "/internal/api/v1/feature-flags/states?owner=",
                        HttpMethod.GET,
                        TestUtil.jsonHttpEntity(),
                        ErrorResponseV2.class);

        // then
        assertThat(missingOwnerResponseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missingOwnerResponseEntity.getBody().errorCode()).isEqualTo("general.technical.field-validation");
        assertThat(blankOwnerResponseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(blankOwnerResponseEntity.getBody().errorCode()).isEqualTo("general.technical.field-validation");
        assertThat(blankOwnerResponseEntity.getBody().fieldErrors()).isNullOrEmpty();
    }

    @Test
    void testThatStatesReturnNotModifiedForCurrentETag() {
        // given
        String owner = newOwner();
        registerFlag(owner);
        String eTag = getStates(owner, null).getHeaders().getETag();

        // when
        ResponseEntity<List<FeatureFlagStateV1Response>> responseEntity = getStates(owner, eTag);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.NOT_MODIFIED);
        assertThat(responseEntity.getBody()).isNull();
    }

    @Test
    void testThatStatesContainActivationStrategyAndChangeETagWhenStateChanges() {
        // given
        String owner = newOwner();
        String name = registerFlag(owner);
        String eTag = getStates(owner, null).getHeaders().getETag();
        featureManager.setFeatureState(
                new FeatureState(new NamedFeature(name), true).setStrategyId(UsernameActivationStrategy.ID)
                        .setParameter(UsernameActivationStrategy.PARAM_USERS, "chuck"));

        // when
        ResponseEntity<List<FeatureFlagStateV1Response>> responseEntity = getStates(owner, eTag);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getETag()).isNotEqualTo(eTag);
        assertThat(responseEntity.getBody()).containsExactly(
                FeatureFlagStateV1Response.builder()
                        .name(name)
                        .enabled(true)
                        .strategyId(UsernameActivationStrategy.ID)
                        .parameters(Map.of(UsernameActivationStrategy.PARAM_USERS, "chuck"))
                        .build());
    }

    @Test
    void testThatRegisterReturnsCreatedForNewFlagAndConflictForExistingFlag() {
        // given
        String owner = newOwner();
        FeatureFlagRegistrationV1Request request = FeatureFlagRegistrationV1Request.builder()
                .name(newFlagName())
                .owner(owner)
                .label("Test flag")
                .defaultEnabled(true)
                .build();

        // when
        ResponseEntity<Void> createdResponseEntity = register(request);
        ResponseEntity<Void> conflictResponseEntity = register(request);

        // then
        assertThat(createdResponseEntity.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(conflictResponseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(getStates(owner, null).getBody())
                .containsExactly(FeatureFlagStateV1Response.builder().name(request.getName()).enabled(true).build());
        FeatureAudit featureAudit = FeatureAudit.find(jdbcClient, request.getName());
        assertThat(featureAudit.createdBy()).isEqualTo(SecurityContextAuditorAware.SYSTEM_USER_ID);
        assertThat(featureAudit.updatedBy()).isEqualTo(SecurityContextAuditorAware.SYSTEM_USER_ID);
        // registering unchanged metadata again does not count as an update
        assertThat(featureAudit.updatedAt()).isEqualTo(featureAudit.createdAt());
    }

    @Test
    void testThatRegisterStoresMetaDataAndUpdatesOnlyMetaDataWhenRegisteredAgain() {
        // given
        String owner = newOwner();
        String name = newFlagName();
        register(FeatureFlagRegistrationV1Request.builder().name(name).owner(owner).label("Old label").build());

        // when
        ResponseEntity<Void> responseEntity = register(
                FeatureFlagRegistrationV1Request.builder()
                        .name(name)
                        .owner(owner)
                        .label("New label")
                        .defaultEnabled(true)
                        .build());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        FeatureMetaData metaData = featureManager.getMetaData(new NamedFeature(name));
        assertThat(metaData.getLabel()).isEqualTo("New label");
        assertThat(metaData.getDefaultFeatureState().isEnabled()).isTrue();
        assertThat(metaData.getGroups()).extracting(FeatureGroup::getLabel).containsExactly(owner);
        // the stored state is kept, only the default of the metadata changes
        assertThat(featureManager.isActive(new NamedFeature(name))).isFalse();
        FeatureAudit featureAudit = FeatureAudit.find(jdbcClient, name);
        assertThat(featureAudit.updatedBy()).isEqualTo(SecurityContextAuditorAware.SYSTEM_USER_ID);
        assertThat(featureAudit.updatedAt()).isAfter(featureAudit.createdAt());
    }

    @Test
    void testThatLabelDefaultsToName() {
        // given
        String name = registerFlag(newOwner());

        // when
        FeatureMetaData metaData = featureManager.getMetaData(new NamedFeature(name));

        // then
        assertThat(metaData.getLabel()).isEqualTo(name);
    }

    @Test
    void testThatRegisterOfFlagOwnedByAnotherServiceIsUnprocessable() {
        // given
        String name = registerFlag(newOwner());

        // when
        ResponseEntity<ErrorResponseV2> responseEntity = registerWithError(
                FeatureFlagRegistrationV1Request.builder().name(name).owner(newOwner()).build());

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(responseEntity.getBody().errorCode()).isEqualTo("feature-flag.business.owned-by-other");
    }

    @Test
    void testThatRegisterReturnsBadRequestForMissingNameOrOwner() {
        // given
        // when
        ResponseEntity<ErrorResponseV2> missingNameResponseEntity = registerWithError(
                FeatureFlagRegistrationV1Request.builder().name(" ").owner(newOwner()).build());
        ResponseEntity<ErrorResponseV2> missingOwnerResponseEntity = registerWithError(
                FeatureFlagRegistrationV1Request.builder().name("TEST_FLAG").build());

        // then
        assertThat(missingNameResponseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missingNameResponseEntity.getBody().errorCode()).isEqualTo("general.technical.field-validation");
        assertThat(missingNameResponseEntity.getBody().fieldErrors()).extracting(FieldErrorV2::field, FieldErrorV2::code)
                .containsExactly(tuple("name", "validation.not-blank"));
        assertThat(missingOwnerResponseEntity.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(missingOwnerResponseEntity.getBody().errorCode()).isEqualTo("general.technical.field-validation");
        assertThat(missingOwnerResponseEntity.getBody().fieldErrors()).extracting(FieldErrorV2::field, FieldErrorV2::code)
                .containsExactly(tuple("owner", "validation.not-blank"));
    }

    private String registerFlag(String owner) {
        String name = newFlagName();
        assertThat(register(FeatureFlagRegistrationV1Request.builder().name(name).owner(owner).build()).getStatusCode())
                .isEqualTo(HttpStatus.CREATED);
        return name;
    }

    private static String newFlagName() {
        return "TEST_" + UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
    }

    private static String newOwner() {
        return "test-service-" + UUID.randomUUID().toString().replace("-", "");
    }

    private ResponseEntity<Void> register(FeatureFlagRegistrationV1Request request) {
        return testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange("/internal/api/v1/feature-flags", HttpMethod.POST, TestUtil.jsonHttpEntity(request), Void.class);
    }

    private ResponseEntity<ErrorResponseV2> registerWithError(FeatureFlagRegistrationV1Request request) {
        return testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(
                        "/internal/api/v1/feature-flags",
                        HttpMethod.POST,
                        TestUtil.jsonHttpEntity(request),
                        ErrorResponseV2.class);
    }

    private ResponseEntity<List<FeatureFlagStateV1Response>> getStates(String owner, @Nullable String eTag) {
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.addAll(TestUtil.jsonHttpEntity().getHeaders());
        if (eTag != null) {
            httpHeaders.setIfNoneMatch(eTag);
        }

        String uri = UriComponentsBuilder.fromPath("/internal/api/v1/feature-flags/states")
                .queryParam("owner", owner)
                .toUriString();

        return testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange(uri, HttpMethod.GET, new HttpEntity<>(httpHeaders), STATES_TYPE);
    }

}
