package dev.usbharu.betterauthidp.identity

import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Component

@Component
class IdentityDatabaseInitializer(
    private val jdbcTemplate: JdbcTemplate,
    private val passwordEncoder: PasswordEncoder,
) : ApplicationRunner {
    override fun run(args: ApplicationArguments) {
        jdbcTemplate.execute(
            """
            create table if not exists identity_users (
                id varchar(64) primary key,
                email varchar(320) not null unique,
                name varchar(200) not null,
                password_hash varchar(200) not null
            )
            """.trimIndent(),
        )
        val userCount = jdbcTemplate.queryForObject(
            "select count(*) from identity_users where email = ?",
            Long::class.java,
            "alice@example.com",
        ) ?: 0
        if (userCount == 0L) {
            jdbcTemplate.update(
                "insert into identity_users (id, email, name, password_hash) values (?, ?, ?, ?)",
                "user_alice",
                "alice@example.com",
                "Alice Example",
                passwordEncoder.encode("password"),
            )
        }
    }
}
