package com.petrukhnov.interview.auth

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import java.security.KeyPairGenerator

@TestConfiguration(proxyBeanMethods = false)
class TestJwkSourceConfiguration {
    @Bean
    fun testJwkSource(): JWKSource<SecurityContext> {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val jwkSet = JWKSet(
            RSAKey.Builder(keyPair.public as java.security.interfaces.RSAPublicKey)
                .privateKey(keyPair.private as java.security.interfaces.RSAPrivateKey)
                .keyID("auth-test-key")
                .build(),
        )
        return JWKSource { selector, _ -> selector.select(jwkSet) }
    }
}
