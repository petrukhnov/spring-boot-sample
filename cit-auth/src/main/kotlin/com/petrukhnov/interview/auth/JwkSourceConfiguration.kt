package com.petrukhnov.interview.auth

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.context.annotation.Profile
import org.springframework.core.io.Resource
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration
import org.springframework.security.oauth2.jwt.JwtDecoder
import java.security.KeyFactory
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import java.util.UUID

@Configuration(proxyBeanMethods = false)
class JwkSourceConfiguration {
    @Bean
    @Profile("!test")
    fun jwkSource(
        @Value("\${auth.oauth.signing.private-key}") privateKeyResource: Resource,
        @Value("\${auth.oauth.signing.public-key}") publicKeyResource: Resource,
    ): JWKSource<SecurityContext> {
        val keyFactory = KeyFactory.getInstance("RSA")
        val privateKey = keyFactory.generatePrivate(
            PKCS8EncodedKeySpec(readPem(privateKeyResource, "PRIVATE KEY")),
        ) as RSAPrivateKey
        val publicKey = keyFactory.generatePublic(
            X509EncodedKeySpec(readPem(publicKeyResource, "PUBLIC KEY")),
        ) as RSAPublicKey
        val keyId = UUID.nameUUIDFromBytes(publicKey.encoded).toString()
        val jwkSet = JWKSet(RSAKey.Builder(publicKey).privateKey(privateKey).keyID(keyId).build())
        return JWKSource { selector, _ -> selector.select(jwkSet) }
    }

    @Bean
    fun jwtDecoder(jwkSource: JWKSource<SecurityContext>): JwtDecoder =
        OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource)

    private fun readPem(resource: Resource, keyType: String): ByteArray =
        resource.inputStream.bufferedReader().use { reader ->
            val pem = reader.readText()
                .replace("-----BEGIN $keyType-----", "")
                .replace("-----END $keyType-----", "")
                .replace(Regex("\\s"), "")
            Base64.getDecoder().decode(pem)
        }
}
