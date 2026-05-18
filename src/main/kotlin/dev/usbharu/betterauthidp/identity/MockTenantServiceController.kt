package dev.usbharu.betterauthidp.identity

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/mock-tenant-service")
class MockTenantServiceController {
    @GetMapping("/tenants/options")
    fun options(@RequestParam email: String): LoginOptionsResponse {
        val domain = email.substringAfter("@", missingDelimiterValue = "").lowercase()
        if (domain != "example.com") {
            return LoginOptionsResponse(email = email, workspaces = emptyList())
        }

        return LoginOptionsResponse(
            email = email,
            workspaces = listOf(
                WorkspaceOption(
                    id = "tenant_example",
                    slug = "example",
                    name = "Example Workspace",
                    domain = "example.com",
                ),
            ),
        )
    }

    @GetMapping("/tenants/{tenantSlug}/members/{userId}")
    fun member(
        @PathVariable tenantSlug: String,
        @PathVariable userId: String,
    ): TenantMembershipResponse {
        if (tenantSlug != "example" || userId != "user_alice") {
            throw NotFoundException()
        }

        return TenantMembershipResponse(
            userId = "user_alice",
            tenantId = "tenant_example",
            tenantSlug = "example",
            tenantName = "Example Workspace",
            roles = listOf("admin", "member"),
        )
    }

    @ResponseStatus(HttpStatus.NOT_FOUND)
    private class NotFoundException : RuntimeException()
}
