package no.nav.dagpenger.tilgangsmaskin

import io.micrometer.core.instrument.Clock
import io.micrometer.core.instrument.Tag
import io.micrometer.prometheusmetrics.PrometheusConfig
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import io.opentelemetry.instrumentation.annotations.WithSpan
import io.prometheus.metrics.model.registry.PrometheusRegistry
import no.nav.dagpenger.cache.Key
import no.nav.dagpenger.cache.Redis
import no.nav.dagpenger.objectMapper
import no.nav.dagpenger.oidc.OidcToken
import tools.jackson.module.kotlin.readValue

private const val KEY_PREFIX = "tilgangsmaskin"
private const val CACHE_HIT_METRIC_NAME = "dp_stpeter_cache_hit"
private const val CACHE_MISS_METRIC_NAME = "dp_stpeter_cache_miss"

class TilgangsmaskinCache(
    val redis: Redis,
) {
    private val prometheus =
        PrometheusMeterRegistry(
            PrometheusConfig.DEFAULT,
            PrometheusRegistry.defaultRegistry,
            Clock.SYSTEM,
        )

    @WithSpan("TilgangsmaskinCache.set")
    suspend fun set(
        token: OidcToken,
        ident: String,
        endpoint: String,
        value: TilgangsmaskinResponse,
    ) {
        redis.set(key(token, ident, endpoint), objectMapper.writeValueAsBytes(value.toCached()))
    }

    @WithSpan("TilgangsmaskinCache.get")
    suspend fun get(
        token: OidcToken,
        ident: String,
        endpoint: String,
    ): TilgangsmaskinResponse? =
        redis[key(token, ident, endpoint)]?.let {
            cacheHit()
            objectMapper.readValue<CachedTilgangsmaskinResponse>(it).toDomain()
        } ?: run {
            cacheMiss()
            null
        }

    private fun key(
        token: OidcToken,
        ident: String,
        endpoint: String,
    ): Key = Key(prefix = KEY_PREFIX, value = "${token.navIdent()}_${endpoint}_$ident")

    fun cacheHitCount(): Double = prometheus.counter(CACHE_HIT_METRIC_NAME, listOf(Tag.of("service", KEY_PREFIX))).count()

    fun cacheMissCount(): Double = prometheus.counter(CACHE_MISS_METRIC_NAME, listOf(Tag.of("service", KEY_PREFIX))).count()

    private fun cacheHit() =
        prometheus
            .counter(
                CACHE_HIT_METRIC_NAME,
                listOf(Tag.of("service", KEY_PREFIX)),
            ).increment()

    private fun cacheMiss() =
        prometheus
            .counter(
                CACHE_MISS_METRIC_NAME,
                listOf(Tag.of("service", KEY_PREFIX)),
            ).increment()
}
