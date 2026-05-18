package dev.usbharu.betterauthidp.identity

import org.springframework.http.HttpStatus
import org.springframework.security.core.AuthenticationException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

data class ErrorResponse(
    val error: String,
    val message: String,
)

@RestControllerAdvice
class RestExceptionHandler {
    @ExceptionHandler(AuthenticationException::class)
    @ResponseStatus(HttpStatus.UNAUTHORIZED)
    fun authenticationException(exception: AuthenticationException): ErrorResponse =
        ErrorResponse(error = "unauthorized", message = exception.message ?: "Unauthorized")
}
