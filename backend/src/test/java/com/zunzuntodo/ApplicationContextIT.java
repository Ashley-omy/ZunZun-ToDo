package com.zunzuntodo;

import org.junit.jupiter.api.Test;

class ApplicationContextIT extends AbstractIntegrationTest {

    @Test
    void contextLoadsAndTheApiReportsItselfUp() {
        api().get().uri("/api/actuator/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("UP");
    }

}
