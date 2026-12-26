package com.petrukhnov.interview.auth

import org.junit.jupiter.api.Test
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.context.annotation.Import
import org.springframework.test.context.ActiveProfiles

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:h2:mem:auth;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
    ],
)
@ActiveProfiles("test")
@Import(TestJwkSourceConfiguration::class)
class AuthApplicationTests {

    @Test
    fun contextLoads() {
    }
}
