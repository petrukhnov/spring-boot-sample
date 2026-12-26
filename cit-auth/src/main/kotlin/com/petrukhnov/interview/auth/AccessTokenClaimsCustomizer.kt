package com.petrukhnov.interview.auth

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2ErrorCodes
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer

@Configuration(proxyBeanMethods = false)
class AccessTokenClaimsCustomizer {
    @Bean
    fun accessTokenCustomizer(
        accounts: ApiAccountRepository,
        accountRoles: ApiAccountRoleRepository,
        roles: ApplicationRoleRepository,
        @Value("\${auth.oauth.audience}") audience: String,
    ): OAuth2TokenCustomizer<JwtEncodingContext> = OAuth2TokenCustomizer { context ->
        if (context.tokenType == OAuth2TokenType.ACCESS_TOKEN) {
            val account = accounts.findByClientId(context.registeredClient.clientId)
                ?.takeIf { it.enabled }
                ?: throw OAuth2AuthenticationException(OAuth2Error(OAuth2ErrorCodes.INVALID_CLIENT))
            val roleIds = accountRoles.findAllByAccountId(account.id).map { it.roleId }
            val roleNames = roles.findAllById(roleIds).map { it.name }.sorted()

            context.claims
                .subject(account.id.toString())
                .audience(listOf(audience))
                .claim("roles", roleNames)
        }
    }
}
