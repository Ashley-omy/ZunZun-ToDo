package com.zunzuntodo;

import com.zunzuntodo.config.OriginSecretFilter;
import com.zunzuntodo.config.ZunZunToDoProperties;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.client.RestTestClient;

/**
 * Base class for integration tests: the whole application over real HTTP, the
 * security filter chain, and a real PostgreSQL migrated by Flyway (NFR-13).
 *
 * <p>The container is a Spring bean wired with {@code @ServiceConnection}, so
 * one PostgreSQL is started for the whole run and shared by every test class
 * through the cached application context. Never H2: partial indexes and check
 * constraints behave differently there.
 *
 * <p>Integration tests are named {@code *IT} and run under Failsafe during
 * {@code ./mvnw verify}; unit tests are named {@code *Test} and run under
 * Surefire.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
public abstract class AbstractIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ZunZunToDoProperties properties;

    /**
     * Requests as the Next.js proxy sends them — with the origin secret. Use
     * this everywhere except in tests about the origin secret itself.
     */
    protected RestTestClient api() {
        return clientBuilder()
                .defaultHeader(OriginSecretFilter.HEADER, this.properties.originSecret())
                .build();
    }

    /** Requests sent straight at the API, as an outsider would send them. */
    protected RestTestClient apiWithoutOriginSecret() {
        return clientBuilder().build();
    }

    private RestTestClient.Builder<?> clientBuilder() {
        return RestTestClient.bindToServer().baseUrl("http://localhost:" + this.port);
    }

}
