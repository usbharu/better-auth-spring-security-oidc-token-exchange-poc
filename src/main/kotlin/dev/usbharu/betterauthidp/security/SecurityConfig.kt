package dev.usbharu.betterauthidp.security

import com.nimbusds.jose.jwk.JWKSet
import com.nimbusds.jose.jwk.RSAKey
import com.nimbusds.jose.jwk.source.ImmutableJWKSet
import com.nimbusds.jose.jwk.source.JWKSource
import com.nimbusds.jose.proc.SecurityContext
import dev.usbharu.betterauthidp.event.EventServiceClient
import dev.usbharu.betterauthidp.identity.IdentityRepository
import dev.usbharu.betterauthidp.identity.TenantServiceClient
import dev.usbharu.betterauthidp.identity.TenantPrincipal
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.config.Customizer
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration
import org.springframework.security.core.userdetails.UserDetailsService
import org.springframework.security.core.userdetails.UsernameNotFoundException
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.oauth2.core.AuthorizationGrantType
import org.springframework.security.oauth2.core.ClientAuthenticationMethod
import org.springframework.security.oauth2.core.OAuth2AuthenticationException
import org.springframework.security.oauth2.core.OAuth2Error
import org.springframework.security.oauth2.core.OAuth2ErrorCodes
import org.springframework.security.oauth2.core.oidc.OidcScopes
import org.springframework.security.oauth2.core.oidc.OidcUserInfo
import org.springframework.security.oauth2.core.oidc.StandardClaimNames
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationConsentService
import org.springframework.security.oauth2.server.authorization.InMemoryOAuth2AuthorizationService
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType
import org.springframework.security.oauth2.server.authorization.client.InMemoryRegisteredClientRepository
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2TokenExchangeAuthenticationToken
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher
import org.springframework.security.web.AuthenticationEntryPoint
import org.springframework.security.web.SecurityFilterChain
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.springframework.http.HttpMethod
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.Principal
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.time.Duration
import java.util.UUID

@Configuration
class SecurityConfig {
    @Bean
    @Order(1)
    fun authorizationServerSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.securityMatcher("/oauth2/**", "/.well-known/**", "/userinfo", "/connect/**")
        http.oauth2AuthorizationServer { authorizationServer ->
            authorizationServer.oidc { oidc ->
                oidc.userInfoEndpoint { userInfo ->
                    userInfo.userInfoMapper { context ->
                        val authentication =
                            context.authorization.getAttribute<org.springframework.security.core.Authentication>(
                                Principal::class.java.name,
                            )
                        val principal = authentication?.principal as? TenantPrincipal
                        OidcUserInfo(userInfoClaims(principal))
                    }
                }
            }
        }

        http.exceptionHandling { exceptions ->
            exceptions.authenticationEntryPoint(frontendLoginEntryPoint())
        }
        http.csrf { csrf -> csrf.disable() }
        http.authorizeHttpRequests { authorize ->
            authorize.anyRequest().authenticated()
        }
        http.oauth2ResourceServer { resourceServer ->
            resourceServer.jwt(Customizer.withDefaults())
        }

        return http.build()
    }

    @Bean
    @Order(2)
    fun applicationSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http.cors(Customizer.withDefaults())
        http.csrf { csrf ->
            csrf.ignoringRequestMatchers(
                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/api/login"),
                PathPatternRequestMatcher.pathPattern(HttpMethod.POST, "/api/logout"),
                PathPatternRequestMatcher.pathPattern("/h2-console/**"),
            )
        }
        http.headers { headers ->
            headers.frameOptions { frameOptions -> frameOptions.sameOrigin() }
        }
        http.formLogin { formLogin -> formLogin.disable() }
        http.httpBasic { httpBasic -> httpBasic.disable() }
        http.authorizeHttpRequests { authorize ->
            authorize
                .requestMatchers(
                    "/api/login",
                    "/api/login/options",
                    "/h2-console/**",
                    "/actuator/health",
                    "/mock-tenant-service/**",
                    "/mock-event-service/**",
                    "/mock-resource-api/**",
                )
                .permitAll()
                .anyRequest()
                .authenticated()
        }
        return http.build()
    }

    @Bean
    fun registeredClientRepository(passwordEncoder: PasswordEncoder): RegisteredClientRepository {
        val client = RegisteredClient.withId(UUID.randomUUID().toString())
            .clientId("better-auth-frontend")
            .clientSecret(passwordEncoder.encode("change-me"))
            .clientName("Better Auth Frontend")
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN)
            .authorizationGrantType(AuthorizationGrantType.TOKEN_EXCHANGE)
            .redirectUri("http://localhost:3000/api/auth/oauth2/callback/spring-idp")
            .scope(OidcScopes.OPENID)
            .scope(OidcScopes.PROFILE)
            .scope(OidcScopes.EMAIL)
            .clientSettings(
                ClientSettings.builder()
                    .requireAuthorizationConsent(false)
                    .requireProofKey(false)
                    .build(),
            )
            .tokenSettings(
                TokenSettings.builder()
                    .accessTokenTimeToLive(Duration.ofMinutes(30))
                    .refreshTokenTimeToLive(Duration.ofHours(8))
                    .reuseRefreshTokens(false)
                    .build(),
            )
            .build()

        return InMemoryRegisteredClientRepository(client)
    }

    @Bean
    fun authorizationService(): OAuth2AuthorizationService = InMemoryOAuth2AuthorizationService()

    @Bean
    fun authorizationConsentService(): OAuth2AuthorizationConsentService = InMemoryOAuth2AuthorizationConsentService()

    @Bean
    fun authorizationServerSettings(): AuthorizationServerSettings =
        AuthorizationServerSettings.builder()
            .issuer("http://localhost:8080")
            .oidcUserInfoEndpoint("/userinfo")
            .build()

    @Bean
    fun tokenCustomizer(eventServiceClient: EventServiceClient): OAuth2TokenCustomizer<JwtEncodingContext> =
        OAuth2TokenCustomizer { context ->
            val principal = context.getPrincipal<org.springframework.security.core.Authentication>().principal
            if (principal is TenantPrincipal) {
                context.claims
                    .claim(StandardClaimNames.SUB, principal.userId)
                    .claim(StandardClaimNames.EMAIL, principal.username)
                    .claim(StandardClaimNames.EMAIL_VERIFIED, true)
                    .claim(StandardClaimNames.NAME, principal.displayName)
                    .claim(StandardClaimNames.PREFERRED_USERNAME, principal.username)
                    .claim("tenant_id", principal.tenantId)
                    .claim("tenant_slug", principal.tenantSlug)
                    .claim("tenant_roles", principal.tenantRoles)

                if (context.tokenType == OAuth2TokenType.ACCESS_TOKEN) {
                    context.claims.claim("scope", context.authorizedScopes)
                }
            }

            val grant = context.getAuthorizationGrant<org.springframework.security.core.Authentication>()
            if (
                context.tokenType == OAuth2TokenType.ACCESS_TOKEN &&
                context.authorizationGrantType == AuthorizationGrantType.TOKEN_EXCHANGE &&
                grant is OAuth2TokenExchangeAuthenticationToken
            ) {
                addEventTokenClaims(context, grant, eventServiceClient)
            }
        }

    @Bean
    fun jwkSource(): JWKSource<SecurityContext> {
        val keyPair = generateRsaKey()
        val publicKey = keyPair.public as RSAPublicKey
        val privateKey = keyPair.private as RSAPrivateKey
        val rsaKey = RSAKey.Builder(publicKey)
            .privateKey(privateKey)
            .keyID(UUID.randomUUID().toString())
            .build()
        return ImmutableJWKSet(JWKSet(rsaKey))
    }

    @Bean
    fun jwtDecoder(jwkSource: JWKSource<SecurityContext>): JwtDecoder =
        OAuth2AuthorizationServerConfiguration.jwtDecoder(jwkSource)

    @Bean
    fun passwordEncoder(): PasswordEncoder = BCryptPasswordEncoder()

    @Bean
    fun userDetailsService(
        identityRepository: IdentityRepository,
        tenantServiceClient: TenantServiceClient,
    ): UserDetailsService =
        UserDetailsService { username ->
            val user = identityRepository.findUserByEmail(username)
                ?: throw UsernameNotFoundException("User not found: $username")
            val tenant = tenantServiceClient.findOptions(user.email).workspaces.firstOrNull()
                ?: throw UsernameNotFoundException("No tenant found for: $username")
            val membership = tenantServiceClient.findMembership(tenant.slug, user.id)
                ?: throw UsernameNotFoundException("No tenant membership found for: $username")
            identityRepository.createPrincipal(user, membership)
        }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val configuration = CorsConfiguration()
        configuration.allowedOrigins = listOf("http://localhost:3000")
        configuration.allowedMethods = listOf("GET", "POST", "OPTIONS")
        configuration.allowedHeaders = listOf("Content-Type")
        configuration.allowCredentials = true

        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", configuration)
        return source
    }

    private fun frontendLoginEntryPoint(): AuthenticationEntryPoint =
        AuthenticationEntryPoint { request: HttpServletRequest, response: HttpServletResponse, _ ->
            val currentUrl = buildString {
                append(request.requestURL)
                if (!request.queryString.isNullOrBlank()) {
                    append("?")
                    append(request.queryString)
                }
            }
            val encodedContinue = URLEncoder.encode(currentUrl, StandardCharsets.UTF_8)
            response.sendRedirect("http://localhost:3000/idp/login?continue=$encodedContinue")
        }

    private fun userInfoClaims(principal: TenantPrincipal?): Map<String, Any> {
        if (principal == null) {
            return emptyMap()
        }
        return mapOf(
            StandardClaimNames.SUB to principal.userId,
            StandardClaimNames.EMAIL to principal.username,
            StandardClaimNames.EMAIL_VERIFIED to true,
            StandardClaimNames.NAME to principal.displayName,
            StandardClaimNames.PREFERRED_USERNAME to principal.username,
            "tenant_id" to principal.tenantId,
            "tenant_slug" to principal.tenantSlug,
            "tenant_roles" to principal.tenantRoles,
        )
    }

    private fun addEventTokenClaims(
        context: JwtEncodingContext,
        grant: OAuth2TokenExchangeAuthenticationToken,
        eventServiceClient: EventServiceClient,
    ) {
        val claims = context.authorization?.accessToken?.claims ?: throwInvalidGrant("Subject token claims are missing.")
        val subject = claims[StandardClaimNames.SUB] as? String ?: throwInvalidGrant("Subject is missing.")
        val email = claims[StandardClaimNames.EMAIL] as? String ?: throwInvalidGrant("Email is missing.")
        val activeTenantId = claims["tenant_id"] as? String ?: throwInvalidGrant("Tenant ID is missing.")
        val tenantSlug = claims["tenant_slug"] as? String ?: throwInvalidGrant("Tenant slug is missing.")
        val tenantRoles = claims["tenant_roles"] as? Collection<*> ?: emptyList<Any>()
        val eventSlug = grant.additionalParameters["event_slug"] as? String ?: throwInvalidRequest("event_slug is required.")
        val audience = grant.audiences.singleOrNull() ?: throwInvalidRequest("Exactly one audience is required.")

        val event = eventServiceClient.findEvent(tenantSlug, eventSlug)
            ?: throwInvalidGrant("Event was not found.")
        if (event.tenantSlug != tenantSlug) {
            throwInvalidGrant("Event tenant does not match subject token tenant.")
        }
        if (event.audience != audience) {
            throwInvalidGrant("Requested audience does not match event audience.")
        }

        val member = eventServiceClient.findMember(tenantSlug, eventSlug, subject)
            ?: throwInvalidGrant("Event membership was not found.")
        if (member.userId != subject || member.eventId != event.id || member.roles.isEmpty()) {
            throwInvalidGrant("Event membership is invalid.")
        }

        context.claims
            .subject(subject)
            .audience(listOf(audience))
            .claim(StandardClaimNames.EMAIL, email)
            .claim("tenant_id", activeTenantId)
            .claim("tenant_slug", tenantSlug)
            .claim("tenant_roles", tenantRoles.filterIsInstance<String>())
            .claim("event_id", event.id)
            .claim("event_slug", event.slug)
            .claim("event_roles", member.roles)
            .claim("token_use", "event")

    }

    private fun throwInvalidGrant(description: String): Nothing {
        throw OAuth2AuthenticationException(OAuth2Error(OAuth2ErrorCodes.INVALID_GRANT, description, null))
    }

    private fun throwInvalidRequest(description: String): Nothing {
        throw OAuth2AuthenticationException(
            OAuth2Error(OAuth2ErrorCodes.INVALID_REQUEST, description, null),
        )
    }

    private fun generateRsaKey(): KeyPair {
        val keyPairGenerator = KeyPairGenerator.getInstance("RSA")
        keyPairGenerator.initialize(2048)
        return keyPairGenerator.generateKeyPair()
    }
}
