package com.its.backend;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/** Full start-up smoke test. Needs a running PostgreSQL, so it only runs when RUN_DB_TESTS=true. */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_DB_TESTS", matches = "true")
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }
}
