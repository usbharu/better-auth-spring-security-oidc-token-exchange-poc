package dev.usbharu.betterauthidp.identity

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository

@Repository
class IdentityRepository(
    private val jdbcTemplate: JdbcTemplate,
) {
    fun findUserByEmail(email: String): IdentityUserRecord? =
        jdbcTemplate.query(
            """
            select id, email, name, password_hash
            from identity_users
            where lower(email) = lower(?)
            """.trimIndent(),
            { rs, _ ->
                IdentityUserRecord(
                    id = rs.getString("id"),
                    email = rs.getString("email"),
                    name = rs.getString("name"),
                    passwordHash = rs.getString("password_hash"),
                )
            },
            email,
        ).firstOrNull()

    fun createPrincipal(user: IdentityUserRecord, membership: TenantMembershipResponse): TenantPrincipal =
        TenantPrincipal(
            userId = user.id,
            email = user.email,
            displayName = user.name,
            tenantId = membership.tenantId,
            tenantSlug = membership.tenantSlug,
            tenantName = membership.tenantName,
            tenantRoles = membership.roles,
        )
}
