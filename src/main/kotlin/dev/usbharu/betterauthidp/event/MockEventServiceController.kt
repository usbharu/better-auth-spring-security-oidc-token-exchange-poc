package dev.usbharu.betterauthidp.event

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/mock-event-service")
class MockEventServiceController {
    @GetMapping("/tenants/{tenantSlug}/events/{eventSlug}")
    fun event(
        @PathVariable tenantSlug: String,
        @PathVariable eventSlug: String,
    ): EventMetadataResponse {
        if (tenantSlug != "example" || eventSlug != "launch") {
            throw NotFoundException()
        }

        return EventMetadataResponse(
            id = "event_launch",
            slug = "launch",
            tenantSlug = "example",
            audience = "first-party-resource",
        )
    }

    @GetMapping("/tenants/{tenantSlug}/events/{eventSlug}/members/{userId}")
    fun member(
        @PathVariable tenantSlug: String,
        @PathVariable eventSlug: String,
        @PathVariable userId: String,
    ): EventMemberResponse {
        if (tenantSlug != "example" || eventSlug != "launch" || userId != "user_alice") {
            throw NotFoundException()
        }

        return EventMemberResponse(
            userId = "user_alice",
            eventId = "event_launch",
            roles = listOf("organizer", "viewer"),
        )
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    private class NotFoundException : RuntimeException()
}
