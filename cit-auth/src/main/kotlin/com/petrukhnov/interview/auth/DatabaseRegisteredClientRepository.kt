package com.petrukhnov.interview.auth

import org.springframework.security.oauth2.core.AuthorizationGrantType
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings
import org.springframework.stereotype.Repository
import java.time.Duration
import java.util.UUID

@Repository
class DatabaseRegisteredClientRepository(
    private val accounts: ApiAccountRepository,
) : RegisteredClientRepository {
    override fun save(registeredClient: RegisteredClient) {
        throw UnsupportedOperationException("OAuth2 client registration is disabled")
    }

    override fun findById(id: String): RegisteredClient? = findEnabledAccount(id)?.let(::toRegisteredClient)

    override fun findByClientId(clientId: String): RegisteredClient? =
        accounts.findByClientId(clientId)
            ?.takeIf { it.enabled }
            ?.let(::toRegisteredClient)

    private fun findEnabledAccount(id: String): ApiAccount? =
        runCatching { UUID.fromString(id) }
            .getOrNull()
            ?.let { accounts.findById(it).orElse(null) }
            ?.takeIf { it.enabled }

    private fun toRegisteredClient(account: ApiAccount): RegisteredClient =
        RegisteredClient.withId(account.id.toString())
            .clientId(account.clientId)
            .clientSecret(account.secretHash)
            .clientAuthenticationMethod(org.springframework.security.oauth2.core.ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .authorizationGrantType(AuthorizationGrantType.CLIENT_CREDENTIALS)
            .scope("api")
            .tokenSettings(
                TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(15))
                    .build(),
            )
            .build()
}
