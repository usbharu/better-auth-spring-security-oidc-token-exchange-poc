package dev.usbharu.betterauthidp.event

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException
import org.springframework.web.util.UriUtils
import java.nio.charset.StandardCharsets

data class EventMetadataResponse(
    val id: String,
    val slug: String,
    val tenantSlug: String,
    val audience: String,
)

data class EventMemberResponse(
    val userId: String,
    val eventId: String,
    val roles: List<String>,
)

@Component
class EventServiceClient(
    @Value("\${app.event-service.base-url:http://localhost:8080/mock-event-service}") baseUrl: String,
) {
    private val restClient = RestClient.builder()
        .baseUrl(baseUrl.trimEnd('/'))
        .build()

    fun findEvent(tenantSlug: String, eventSlug: String): EventMetadataResponse? =
        getOrNull("/tenants/{tenantSlug}/events/{eventSlug}", tenantSlug, eventSlug)

    fun findMember(tenantSlug: String, eventSlug: String, userId: String): EventMemberResponse? =
        getOrNull("/tenants/{tenantSlug}/events/{eventSlug}/members/{userId}", tenantSlug, eventSlug, userId)

    private inline fun <reified T : Any> getOrNull(path: String, vararg variables: String): T? =
        try {
            restClient.get()
                .uri(path, *variables.map(::encode).toTypedArray())
                .retrieve()
                .body(T::class.java)
        } catch (exception: RestClientResponseException) {
            if (exception.statusCode.is4xxClientError) {
                null
            } else {
                throw exception
            }
        }

    private fun encode(value: String): String = UriUtils.encodePathSegment(value, StandardCharsets.UTF_8)
}
