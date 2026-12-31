package com.zunzuntodo.config;

import com.zunzuntodo.AbstractIntegrationTest;
import org.junit.jupiter.api.Test;

/**
 * Only the Next.js proxy may call the API (SDS 5.5, decision 11).
 */
class OriginSecretFilterIT extends AbstractIntegrationTest {

    @Test
    void requestsWithoutTheOriginSecretAreRejected() {
        apiWithoutOriginSecret().get().uri("/api/v1/users/me")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void requestsWithAWrongOriginSecretAreRejected() {
        apiWithoutOriginSecret().get().uri("/api/v1/users/me")
                .header(OriginSecretFilter.HEADER, "not-the-secret")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void requestsWithTheOriginSecretReachAuthorization() {
        // Past the filter, so the answer is "not signed in" rather than "not from the proxy".
        api().get().uri("/api/v1/users/me")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void healthEndpointIsReachableWithoutTheOriginSecret() {
        apiWithoutOriginSecret().get().uri("/api/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

}
