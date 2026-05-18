package dev.usbharu.betterauthidp.identity

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.security.web.context.HttpSessionSecurityContextRepository
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

@RestController
class RestLoginController(
    private val identityRepository: IdentityRepository,
    private val tenantServiceClient: TenantServiceClient,
    private val passwordEncoder: PasswordEncoder,
) {
    private val securityContextRepository = HttpSessionSecurityContextRepository()

    @GetMapping("/api/login/options")
    fun options(@RequestParam email: String): LoginOptionsResponse =
        tenantServiceClient.findOptions(email)

    @PostMapping("/api/login")
    fun login(
        @RequestBody request: LoginRequest,
        servletRequest: HttpServletRequest,
        servletResponse: HttpServletResponse,
    ): LoginResponse {
        val user = identityRepository.findUserByEmail(request.email)
            ?: throw BadCredentialsException("Invalid email, password, or workspace.")
        val membership = tenantServiceClient.findMembership(request.tenantSlug, user.id)
            ?: throw BadCredentialsException("Invalid email, password, or workspace.")

        if (!passwordEncoder.matches(request.password, user.passwordHash)) {
            throw BadCredentialsException("Invalid email, password, or workspace.")
        }

        val principal = identityRepository.createPrincipal(user, membership)
        val authentication = UsernamePasswordAuthenticationToken(principal, null, principal.authorities)
        val context = SecurityContextHolder.createEmptyContext()
        context.authentication = authentication
        SecurityContextHolder.setContext(context)
        securityContextRepository.saveContext(context, servletRequest, servletResponse)

        return LoginResponse(
            user = UserResponse(id = principal.userId, email = principal.username, name = principal.displayName),
            tenant = TenantResponse(
                id = principal.tenantId,
                slug = principal.tenantSlug,
                name = principal.tenantName,
                roles = principal.tenantRoles,
            ),
        )
    }

    @PostMapping("/api/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun logout(servletRequest: HttpServletRequest) {
        SecurityContextHolder.clearContext()
        servletRequest.getSession(false)?.invalidate()
    }
}
