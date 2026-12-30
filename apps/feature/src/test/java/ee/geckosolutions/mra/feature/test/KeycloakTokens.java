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
package ee.geckosolutions.mra.feature.test;

import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.json.JsonMapper;

public final class KeycloakTokens {

    public static final String USERNAME = "feature-admin";
    public static final String SUBJECT = "04f47c28-9097-455e-806c-1ebc6a6295ed";

    private static final RSAKey RSA_KEY = generateRsaKey();

    private KeycloakTokens() {
    }

    public static String jwkSet() {
        return new JWKSet(RSA_KEY.toPublicJWK()).toString();
    }

    public static String tokenResponse(@Nullable String nonce) {
        return JsonMapper.shared()
                .writeValueAsString(
                        Map.of(
                                "access_token",
                                "test-access-token",
                                "token_type",
                                "Bearer",
                                "expires_in",
                                300,
                                "id_token",
                                idToken(nonce)));
    }

    private static String idToken(@Nullable String nonce) {
        Instant now = Instant.now();
        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder().issuer("https://kc.mra.local:8443/realms/mra")
                .subject(SUBJECT)
                .audience(List.of("mra-feature"))
                .issueTime(Date.from(now))
                .expirationTime(Date.from(now.plusSeconds(300)))
                .claim("nonce", nonce)
                .claim("preferred_username", USERNAME)
                .build();
        SignedJWT signedJwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(RSA_KEY.getKeyID()).build(),
                claimsSet);
        try {
            signedJwt.sign(new RSASSASigner(RSA_KEY));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return signedJwt.serialize();
    }

    private static RSAKey generateRsaKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

}
