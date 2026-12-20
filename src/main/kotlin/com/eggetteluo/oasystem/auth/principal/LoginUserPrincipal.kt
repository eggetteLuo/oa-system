package com.eggetteluo.oasystem.auth.principal

import org.springframework.security.core.AuthenticatedPrincipal
import java.util.UUID

data class LoginUserPrincipal(
    val userId: UUID,
    private val username: String
) : AuthenticatedPrincipal {

    override fun getName(): String = username

}