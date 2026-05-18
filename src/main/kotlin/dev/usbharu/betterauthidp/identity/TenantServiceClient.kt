package dev.usbharu.betterauthidp.identity

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.util.UriUtils
import java.nio.charset.StandardCharsets

@Component
class TenantServiceClient(
    @Value("\${app.tenant-service.base-url:http://localhost:8080/mock-tenant-service}") baseUrl: String,
) {
    private val restClient = RestClient.builder()
        .baseUrl(baseUrl.trimEnd('/'))
        .build()

    fun findOptions(email: String): LoginOptionsResponse =
        restClient.get()
            .uri { builder -> builder.path("/tenants/options").queryParam("email", email).build() }
            .retrieve()
            .body(LoginOptionsResponse::class.java)
            ?: LoginOptionsResponse(email = email, workspaces = emptyList())

    fun findMembership(tenantSlug: String, userId: String): TenantMembershipResponse? =
        try {
            restClient.get()
                .uri("/tenants/{tenantSlug}/members/{userId}", encode(tenantSlug), encode(userId))
                .retrieve()
                .body(TenantMembershipResponse::class.java)
        } catch (exception: RestClientResponseException) {
            if (exception.statusCode.is4xxClientError) {
                null
            } else {
                throw exception
            }
        }

    private fun encode(value: String): String = UriUtils.encodePathSegment(value, StandardCharsets.UTF_8)
}
