package dev.usbharu.betterauthidp.identity

import org.springframework.security.core.GrantedAuthority
import org.springframework.security.core.authority.FactorGrantedAuthority
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.UserDetails
import java.time.Instant

data class WorkspaceOption(
    val id: String? = null,
    val slug: String,
    val name: String,
    val domain: String,
)

data class LoginOptionsResponse(
    val email: String,
    val workspaces: List<WorkspaceOption>,
)

data class LoginRequest(
    val email: String,
    val password: String,
    val tenantSlug: String,
)

data class LoginResponse(
    val user: UserResponse,
    val tenant: TenantResponse,
)

data class UserResponse(
    val id: String,
    val email: String,
    val name: String,
)

data class TenantResponse(
    val id: String,
    val slug: String,
    val name: String,
    val roles: List<String>,
)

data class TenantMembershipResponse(
    val userId: String,
    val tenantId: String,
    val tenantSlug: String,
    val tenantName: String,
    val roles: List<String>,
)

data class IdentityUserRecord(
    val id: String,
    val email: String,
    val name: String,
    val passwordHash: String,
)

data class TenantRecord(
    val id: String,
    val slug: String,
    val name: String,
    val domain: String,
)

data class MembershipRecord(
    val userId: String,
    val tenantId: String,
    val roles: List<String>,
)

data class TenantPrincipal(
    val userId: String,
    private val email: String,
    val displayName: String,
    val tenantId: String,
    val tenantSlug: String,
    val tenantName: String,
    val tenantRoles: List<String>,
) : UserDetails {
    private val grantedAuthorities =
        tenantRoles.map { SimpleGrantedAuthority("ROLE_${it.uppercase()}") } +
            FactorGrantedAuthority.withAuthority(FactorGrantedAuthority.PASSWORD_AUTHORITY)
                .issuedAt(Instant.now())
                .build()

    override fun getAuthorities(): Collection<GrantedAuthority> = grantedAuthorities

    override fun getPassword(): String? = null

    override fun getUsername(): String = email

    override fun isAccountNonExpired(): Boolean = true

    override fun isAccountNonLocked(): Boolean = true

    override fun isCredentialsNonExpired(): Boolean = true

    override fun isEnabled(): Boolean = true
}
