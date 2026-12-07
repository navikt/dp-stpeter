package no.nav.dagpenger.tilgangsmaskin

import io.opentelemetry.instrumentation.annotations.WithSpan
import no.nav.dagpenger.api.models.IdentForesporsel
import no.nav.dagpenger.oidc.OidcToken

interface TilgangsmaskinClientInterface {
    @WithSpan("harTilgangTilPersonKomplett")
    suspend fun harTilgangTilPersonKomplett(
        ident: IdentForesporsel,
        token: OidcToken,
        callId: String?,
    ): TilgangsmaskinResponse

    @WithSpan("harTilgangTilPersonKjerne")
    suspend fun harTilgangTilPersonKjerne(
        ident: IdentForesporsel,
        token: OidcToken,
        callId: String?,
    ): TilgangsmaskinResponse
}
