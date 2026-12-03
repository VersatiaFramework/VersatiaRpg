package dev.versatia.rpg.characters.skin

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import dev.versatia.Phase
import dev.versatia.config.Value
import dev.versatia.di.LocalBean
import dev.versatia.lifecycle.AutoInvoke
import dev.versatia.util.type.Secret
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.logging.Logger

/**
 * The skin API: the skins of the skins folder for other servers, over HTTP, read-only and with a bearer token. Off unless
 * `skin-api.enabled` is set in config.yml. It listens on `skin-api.host`, `127.0.0.1` by default, so that another server
 * reaches it through a tunnel or a TLS reverse proxy, never straight from the internet. See docs/characters.md.
 *
 * - `GET /v1/skins`: each look with the ranks it has a skin for.
 * - `GET /v1/skins/<look>[/<rank>]`: the skin of the look for the rank (the default one when it has none for it), as its
 *   `value` and `signature`, with the rank it is. 404 when no file gives the look a skin.
 * - `GET /v1/groups`: the path of every skin of the own groups.
 * - `GET /v1/groups/<path>`: the skin at the path, as its `value` and `signature`; for a group, the paths of its skins.
 *   404 when no file gives a skin there.
 */
@LocalBean
internal class SkinApi(private val settings: SkinSettings, private val logger: Logger) {
    @Value("skin-api.enabled")
    var enabled = false

    @Value("skin-api.host")
    var host = "127.0.0.1"

    @Value("skin-api.port")
    var port = 8760

    /** The bearer token a request carries as `Authorization: Bearer <token>`; empty by default, which fails a start with the API on. */
    @Value("skin-api.token")
    var token = Secret.EMPTY

    private var server: HttpServer? = null
    private var executor: ExecutorService? = null

    /** Starts the API again with the values read; a reload applies a changed port, host or token. */
    @AutoInvoke(Phase.PLUGIN_RELOAD_OR_START)
    fun restart() {
        stop()
        if (!enabled) return
        check(!token.isEmpty()) { "skin-api.token is empty, so the skin API would open to anyone: set a token in config.yml, or set skin-api.enabled to false" }
        val pool = Executors.newFixedThreadPool(WORKERS) { task -> Thread(task, "versatia-rpg-skin-api").apply { isDaemon = true } }
        val http = HttpServer.create(InetSocketAddress(InetAddress.getByName(host), port), 0)
        http.executor = pool
        http.createContext("/") { exchange -> handle(exchange) }
        http.start()
        server = http
        executor = pool
        logger.info("Skin API listening on $host:$port")
    }

    @AutoInvoke(Phase.PLUGIN_STOP)
    fun stop() {
        server?.stop(0)
        executor?.shutdownNow()
        server = null
        executor = null
    }

    private fun handle(exchange: HttpExchange) {
        try {
            val expected = "Bearer ${token.reveal()}".toByteArray(StandardCharsets.UTF_8)
            val given = exchange.requestHeaders.getFirst("Authorization").orEmpty().toByteArray(StandardCharsets.UTF_8)
            if (!MessageDigest.isEqual(expected, given)) {
                respond(exchange, 401, """{"error":"unauthorized"}""")
                return
            }
            if (exchange.requestMethod != "GET") {
                respond(exchange, 405, """{"error":"only GET is served"}""")
                return
            }
            val segments = exchange.requestURI.rawPath.split('/').drop(1).map { URLDecoder.decode(it, StandardCharsets.UTF_8) }
            val catalog = settings.catalog
            when {
                segments == listOf("v1", "skins") -> respond(exchange, 200, listJson(catalog.skinIds()))
                segments.take(2) == listOf("v1", "groups") -> {
                    val path = segments.drop(2).joinToString("/")
                    val skin = catalog.groups[path]
                    val within = catalog.groupSkins(path).keys
                    when {
                        skin != null -> respond(exchange, 200, groupSkinJson(path, skin))
                        path.isEmpty() || within.isNotEmpty() -> respond(exchange, 200, pathsJson(within))
                        else -> respond(exchange, 404, """{"error":"no skin at this path"}""")
                    }
                }
                segments.size in 3..4 && segments[0] == "v1" && segments[1] == "skins" -> {
                    val look = segments[2]
                    val rank = segments.getOrNull(3) ?: SkinSettings.DEFAULT_RANK
                    val skin = catalog.skin(look, rank)
                    if (skin == null) respond(exchange, 404, """{"error":"no skin of the look $look"}""")
                    else respond(exchange, 200, skinJson(look, rank, skin))
                }
                else -> respond(exchange, 404, """{"error":"not found"}""")
            }
        } catch (e: Exception) {
            logger.warning("Skin API request failed: ${e.message}")
            runCatching { respond(exchange, 500, """{"error":"internal"}""") }
        } finally {
            exchange.close()
        }
    }

    private fun listJson(ids: Map<String, Set<String>>) = ids.entries.joinToString(prefix = "{\"looks\":{", postfix = "}}") { (look, ranks) ->
        "${quote(look)}:[${ranks.sorted().joinToString { quote(it) }}]"
    }

    private fun skinJson(look: String, rank: String, skin: Skin) =
        "{\"look\":${quote(look)},\"rank\":${quote(rank)},\"value\":${quote(skin.value)},\"signature\":${quote(skin.signature)}}"

    private fun pathsJson(paths: Set<String>) = paths.joinToString(separator = ",", prefix = "{\"skins\":[", postfix = "]}") { quote(it) }

    private fun groupSkinJson(path: String, skin: Skin) =
        "{\"path\":${quote(path)},\"value\":${quote(skin.value)},\"signature\":${quote(skin.signature)}}"

    private fun respond(exchange: HttpExchange, status: Int, body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.add("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(status, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    private companion object {
        const val WORKERS = 2

        /** A JSON string of [text]; the looks and the textures are plain ASCII, but the escaping does not rely on it. */
        fun quote(text: String) = buildString {
            append('"')
            for (c in text) when {
                c == '"' || c == '\\' -> append('\\').append(c)
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
            append('"')
        }
    }
}
