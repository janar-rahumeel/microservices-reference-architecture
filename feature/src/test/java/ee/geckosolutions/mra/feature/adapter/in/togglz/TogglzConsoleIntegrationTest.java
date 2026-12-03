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
package ee.geckosolutions.mra.feature.adapter.in.togglz;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ee.geckosolutions.mra.common.context.access.application.AuthenticationService;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagRegistrationV1Request;
import ee.geckosolutions.mra.common.contract.feature.web.dto.FeatureFlagStateV1Response;
import ee.geckosolutions.mra.common.test.TestUtil;
import ee.geckosolutions.mra.feature.config.persistence.SecurityContextAuditorAware;
import ee.geckosolutions.mra.feature.test.AbstractWebIntegrationTest;
import ee.geckosolutions.mra.feature.test.FeatureAudit;
import ee.geckosolutions.mra.feature.test.IntegrationTestConfiguration;
import ee.geckosolutions.mra.feature.test.KeycloakTokens;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.cache.CacheManager;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;
import org.togglz.core.manager.FeatureManager;
import org.togglz.core.repository.FeatureState;
import org.togglz.core.util.NamedFeature;
import tools.jackson.databind.json.JsonMapper;

class TogglzConsoleIntegrationTest extends AbstractWebIntegrationTest {

    private static final String CONSOLE_INDEX_PATH = "/togglz-console/index";
    private static final String CSRF_PARAMETER_NAME = "_csrf";
    private static final Pattern CSRF_TOKEN_PATTERN = Pattern
            .compile("name=\"" + CSRF_PARAMETER_NAME + "\" value=\"([^\"]+)\"");

    private static final String SUPER_ADMIN_AUTHORITY = "ROLE_SUPER_ADMIN";
    private static final String CORE_SERVICE_USER_URL = "http://core.test/internal/api/v1/users/" + KeycloakTokens.SUBJECT;
    private static final String KEYCLOAK_TOKEN_URL = "http://kc.test/realms/mra/protocol/openid-connect/token";
    private static final String KEYCLOAK_JWK_SET_URL = "http://kc.test/realms/mra/protocol/openid-connect/certs";
    private static final String KEYCLOAK_CLIENT_BASIC_AUTHORIZATION = "Basic "
            + Base64.getEncoder().encodeToString("mra-feature:mra-feature-secret".getBytes(StandardCharsets.UTF_8));

    @Autowired
    private FeatureManager featureManager;

    @Autowired
    private JdbcClient jdbcClient;

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    @Qualifier(IntegrationTestConfiguration.IDENTITY_PROVIDER_MOCK_REST_SERVICE_SERVER_BEAN_NAME)
    private MockRestServiceServer identityProviderMockRestServiceServer;

    @Autowired
    @Qualifier(IntegrationTestConfiguration.CORE_SERVICE_MOCK_REST_SERVICE_SERVER_BEAN_NAME)
    private MockRestServiceServer coreServiceMockRestServiceServer;

    @BeforeEach
    void resetAuthenticatedUser() {
        givenAuthenticatedUserAuthorities(SUPER_ADMIN_AUTHORITY);
        Objects.requireNonNull(cacheManager.getCache(AuthenticationService.USER_CACHE_NAME), "User details cache must exist")
                .clear();
    }

    @Test
    void testThatTogglzConsoleRedirectsToKeycloakLoginWhenNotAuthenticated() {
        // given
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.setAccept(List.of(MediaType.TEXT_HTML));

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange(CONSOLE_INDEX_PATH, HttpMethod.GET, new HttpEntity<>(httpHeaders), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(responseEntity.getHeaders().getLocation()).isNotNull()
                .satisfies(location -> assertThat(location.getPath()).isEqualTo("/oauth2/authorization/keycloak"));
    }

    @Test
    void testThatTogglzConsoleIsForbiddenWithoutSuperAdminRole() {
        // given
        givenAuthenticatedUserAuthorities("ROLE_USER");
        HttpHeaders httpHeaders = cookieHeaders(login());
        httpHeaders.setAccept(List.of(MediaType.TEXT_HTML));

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange(CONSOLE_INDEX_PATH, HttpMethod.GET, new HttpEntity<>(httpHeaders), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void testThatLoginSessionIsStoredInDatabase() {
        // given
        // when
        login();

        // then
        assertThat(
                jdbcClient.sql("SELECT COUNT(*) FROM spring_session WHERE principal_name = :principalName")
                        .param("principalName", KeycloakTokens.USERNAME)
                        .query(Long.class)
                        .single())
                .isPositive();
    }

    @Test
    void testThatRootRedirectsToTogglzConsole() {
        // given
        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange("/", HttpMethod.GET, new HttpEntity<>(cookieHeaders(login())), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(responseEntity.getHeaders().getLocation()).isNotNull()
                .satisfies(location -> assertThat(location.getPath()).isEqualTo(CONSOLE_INDEX_PATH));
    }

    @Test
    void testThatTogglzConsoleListsRegisteredFlagsGroupedByOwner() {
        // given
        register(
                FeatureFlagRegistrationV1Request.builder()
                        .name("CORE_TEST_FLAG")
                        .owner("core")
                        .label("Core test flag")
                        .build());
        register(
                FeatureFlagRegistrationV1Request.builder()
                        .name("EXPERIMENTAL_TOKEN_TEST_FLAG")
                        .owner("experimental-token")
                        .label("Experimental token test flag")
                        .build());

        // when
        ResponseEntity<String> responseEntity = testRestTemplate
                .exchange(CONSOLE_INDEX_PATH, HttpMethod.GET, htmlHttpEntity(login()), String.class);

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(responseEntity.getHeaders().getContentType()).isNotNull()
                .satisfies(contentType -> assertThat(contentType.isCompatibleWith(MediaType.TEXT_HTML)).isTrue());
        assertThat(responseEntity.getBody()).contains("CORE_TEST_FLAG")
                .contains("Core test flag")
                .contains("EXPERIMENTAL_TOKEN_TEST_FLAG")
                .contains("Experimental token test flag")
                .containsPattern(groupTab("core"))
                .containsPattern(groupTab("experimental-token"))
                .doesNotContainPattern(groupTab("experimental"));
    }

    private static Pattern groupTab(String group) {
        return Pattern.compile(">\\s*" + Pattern.quote(group) + "\\s*</a>");
    }

    @Test
    void testThatFlagEnabledThroughTogglzConsoleIsServedToClients() {
        // given
        String key = "CONSOLE_TEST_FLAG";
        register(FeatureFlagRegistrationV1Request.builder().name(key).owner("console-test").build());
        String sessionCookie = login();

        try {
            // when
            ResponseEntity<String> responseEntity = submitEnableForm(sessionCookie, key, csrfToken(sessionCookie));

            // then
            assertThat(responseEntity.getStatusCode().isError()).isFalse();
            List<FeatureFlagStateV1Response> states = testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                    .exchange(
                            "/internal/api/v1/feature-flags/states?owner=console-test",
                            HttpMethod.GET,
                            HttpEntity.EMPTY,
                            new ParameterizedTypeReference<List<FeatureFlagStateV1Response>>() {
                            })
                    .getBody();
            assertThat(states).contains(FeatureFlagStateV1Response.builder().name(key).enabled(true).build());
            FeatureAudit featureAudit = FeatureAudit.find(jdbcClient, key);
            assertThat(featureAudit.createdBy()).isEqualTo(SecurityContextAuditorAware.SYSTEM_USER_ID);
            assertThat(featureAudit.updatedBy()).isEqualTo(UUID.fromString(KeycloakTokens.SUBJECT));
            assertThat(featureAudit.updatedAt()).isAfter(featureAudit.createdAt());
        } finally {
            featureManager.setFeatureState(new FeatureState(new NamedFeature(key), false));
        }
    }

    @Test
    void testThatTogglzConsoleEditIsForbiddenWithInvalidCsrfToken() {
        // given
        String key = "CONSOLE_CSRF_TEST_FLAG";
        register(FeatureFlagRegistrationV1Request.builder().name(key).owner("console-csrf-test").build());
        String sessionCookie = login();

        // when
        ResponseEntity<String> responseEntity = submitEnableForm(sessionCookie, key, "invalid-token");

        // then
        assertThat(responseEntity.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(featureManager.getFeatureState(new NamedFeature(key)).isEnabled()).isFalse();
    }

    private String csrfToken(String sessionCookie) {
        String indexPage = testRestTemplate
                .exchange(CONSOLE_INDEX_PATH, HttpMethod.GET, htmlHttpEntity(sessionCookie), String.class)
                .getBody();
        assertThat(indexPage).isNotNull();
        Matcher csrfTokenMatcher = CSRF_TOKEN_PATTERN.matcher(indexPage);
        assertThat(csrfTokenMatcher.find()).isTrue();
        return csrfTokenMatcher.group(1);
    }

    private ResponseEntity<String> submitEnableForm(String sessionCookie, String key, String csrfToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add(CSRF_PARAMETER_NAME, csrfToken);
        form.add("t", "0");
        form.add("f", key);
        form.add("enabled", "enabled");
        HttpHeaders httpHeaders = cookieHeaders(sessionCookie);
        httpHeaders.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        return testRestTemplate
                .exchange("/togglz-console/edit", HttpMethod.POST, new HttpEntity<>(form, httpHeaders), String.class);
    }

    private void register(FeatureFlagRegistrationV1Request request) {
        testRestTemplate.withBasicAuth(SERVER_USERNAME, SERVER_PASSWORD)
                .exchange("/internal/api/v1/feature-flags", HttpMethod.POST, TestUtil.jsonHttpEntity(request), Void.class);
    }

    private static HttpEntity<Void> htmlHttpEntity(String sessionCookie) {
        HttpHeaders httpHeaders = cookieHeaders(sessionCookie);
        httpHeaders.setAccept(List.of(MediaType.TEXT_HTML));
        return new HttpEntity<>(httpHeaders);
    }

    private void givenAuthenticatedUserAuthorities(String... authorities) {
        coreServiceMockRestServiceServer.reset();
        coreServiceMockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(CORE_SERVICE_USER_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(
                        withSuccess(
                                JsonMapper.shared()
                                        .writeValueAsString(Map.of("id", KeycloakTokens.SUBJECT, "authorities", authorities)),
                                MediaType.APPLICATION_JSON));
    }

    private void givenIdentityProviderIssuesTokens(@Nullable String nonce) {
        identityProviderMockRestServiceServer.reset();
        identityProviderMockRestServiceServer.expect(ExpectedCount.once(), requestTo(KEYCLOAK_TOKEN_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, KEYCLOAK_CLIENT_BASIC_AUTHORIZATION))
                .andExpect(
                        content().formDataContains(
                                Map.of(
                                        "grant_type",
                                        "authorization_code",
                                        "code",
                                        "test-code",
                                        "redirect_uri",
                                        testRestTemplate.getRootUri() + "/login/oauth2/code/keycloak")))
                .andRespond(withSuccess(KeycloakTokens.tokenResponse(nonce), MediaType.APPLICATION_JSON));
        identityProviderMockRestServiceServer.expect(ExpectedCount.manyTimes(), requestTo(KEYCLOAK_JWK_SET_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(KeycloakTokens.jwkSet(), MediaType.APPLICATION_JSON));
    }

    private String login() {
        ResponseEntity<Void> authorizationResponseEntity = testRestTemplate
                .exchange("/oauth2/authorization/keycloak", HttpMethod.GET, HttpEntity.EMPTY, Void.class);
        assertThat(authorizationResponseEntity.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        URI authorizationUri = authorizationResponseEntity.getHeaders().getLocation();
        assertThat(authorizationUri).isNotNull();
        MultiValueMap<String, String> queryParams = UriComponentsBuilder.fromUri(authorizationUri).build().getQueryParams();
        assertThat(queryParams.getFirst("code_challenge_method")).isEqualTo("S256");
        givenIdentityProviderIssuesTokens(queryParams.getFirst("nonce"));

        URI callbackUri = UriComponentsBuilder.fromPath("/login/oauth2/code/keycloak")
                .queryParam("code", "test-code")
                .queryParam("state", queryParams.getFirst("state"))
                .build(true)
                .toUri();
        ResponseEntity<Void> callbackResponseEntity = testRestTemplate.exchange(
                callbackUri,
                HttpMethod.GET,
                new HttpEntity<>(cookieHeaders(sessionCookie(authorizationResponseEntity))),
                Void.class);
        assertThat(callbackResponseEntity.getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(callbackResponseEntity.getHeaders().getLocation()).isNotNull()
                .satisfies(location -> assertThat(location.toString()).doesNotContain("error"));
        return sessionCookie(callbackResponseEntity);
    }

    private static HttpHeaders cookieHeaders(String sessionCookie) {
        HttpHeaders httpHeaders = new HttpHeaders();
        httpHeaders.add(HttpHeaders.COOKIE, sessionCookie);
        return httpHeaders;
    }

    private static String sessionCookie(ResponseEntity<?> responseEntity) {
        List<String> cookies = responseEntity.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE);
        return cookies.stream()
                .filter(cookie -> cookie.startsWith("MRA_FEATURE_SESSION="))
                .map(cookie -> cookie.substring(0, cookie.indexOf(';')))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No session cookie in " + cookies));
    }

}
