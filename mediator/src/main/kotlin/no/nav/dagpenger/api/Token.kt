package no.nav.dagpenger.api

import io.ktor.http.auth.HttpAuthHeader
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.log
import io.ktor.server.auth.parseAuthorizationHeader
import no.nav.dagpenger.oidc.OidcToken

fun ApplicationCall.token(): OidcToken {
    val token: String = requireNotNull(this.bearerToken) { "Bearer token is missing" }
    return OidcToken(token)
}

private val ApplicationCall.bearerToken: String? get() {
    val httpAuthHeader = request.parseAuthorizationHeader() ?: return null
    if (httpAuthHeader !is HttpAuthHeader.Single) {
        application.log.warn("Multiple Authorization headers, cannot determine which one to use")
        return null
    }
    return httpAuthHeader.blob
}
