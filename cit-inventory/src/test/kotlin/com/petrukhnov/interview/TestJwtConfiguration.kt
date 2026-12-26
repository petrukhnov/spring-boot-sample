package com.petrukhnov.interview

import com.petrukhnov.interview.config.resourceServerJwtValidator
import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder

@TestConfiguration(proxyBeanMethods = false)
class TestJwtConfiguration {
    private val signingKey = RSAKeyGenerator(2048).keyID("resource-test-key").generate()

    @Bean
    fun testJwtEncoder(): JwtEncoder = NimbusJwtEncoder(
        ImmutableJWKSet(JWKSet(signingKey)),
    )

    @Bean
    @Primary
    fun testJwtDecoder(
        @Value("\${auth.oauth.issuer}") issuer: String,
        @Value("\${auth.oauth.audience}") audience: String,
    ): JwtDecoder = NimbusJwtDecoder.withPublicKey(signingKey.toRSAPublicKey()).build().also {
        it.setJwtValidator(resourceServerJwtValidator(issuer, audience))
    }
}