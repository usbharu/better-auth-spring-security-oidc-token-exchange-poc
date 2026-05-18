package dev.usbharu.betterauthidp.event

import org.springframework.http.HttpHeaders
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/mock-resource-api")
class MockResourceApiController(
    private val jwtDecoder: JwtDecoder,
) {
    @GetMapping("/events/{eventSlug}/{*path}")
    fun resource(
        @PathVariable eventSlug: String,
        @PathVariable path: String,
        @RequestHeader(HttpHeaders.AUTHORIZATION) authorization: String,
    ): Map<String, Any?> {
        val token = authorization.removePrefix("Bearer ").trim()
        val jwt = jwtDecoder.decode(token)

        return mapOf(
            "ok" to true,
            "eventSlug" to eventSlug,
            "path" to path,
            "subject" to jwt.subject,
            "audience" to jwt.audience,
            "tenantSlug" to jwt.claims["tenant_slug"],
            "eventRoles" to jwt.claims["event_roles"],
            "tokenUse" to jwt.claims["token_use"],
        )
    }
}
