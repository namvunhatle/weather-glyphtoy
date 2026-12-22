package com.weatherglyph.toy

import com.sun.net.httpserver.HttpServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.net.InetSocketAddress

class CitySearchTest {
    private val answer = """{"results":[
        {"name":"Hanoi","latitude":21.0245,"longitude":105.84117,"country":"Vietnam","admin1":"Hanoi"},
        {"name":"Nowhere","latitude":-1.04,"longitude":-2.06}
    ],"generationtime_ms":0.5}"""

    private fun serve(status: Int, body: String, query: StringBuilder = StringBuilder(), run: (CitySearch) -> Unit) {
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/") { exchange ->
            query.append(exchange.requestURI.rawQuery)
            exchange.sendResponseHeaders(status, body.toByteArray().size.toLong())
            exchange.responseBody.use { it.write(body.toByteArray()) }
        }
        server.start()
        try {
            run(CitySearch("http://127.0.0.1:${server.address.port}/search") { true })
        } finally {
            server.stop(0)
        }
    }

    @Test
    fun `parses places and rounds the picked one`() {
        val places = parseCities(answer)!!
        assertEquals("Hanoi, Vietnam", places[0].region)
        assertEquals("", places[1].region)
        assertEquals(City("Hanoi", 210, 1058), places[0].toCity())
        assertEquals(City("Nowhere", -10, -21), places[1].toCity())
    }

    @Test
    fun `no results, and answers that are not results`() {
        assertEquals(emptyList<CityHit>(), parseCities("""{"generationtime_ms":0.2}"""))
        assertNull(parseCities("""{"error":true,"reason":"x"}"""))
        assertNull(parseCities("<html>"))
        assertNull(parseCities("""{"results":[{"name":"x"}]}"""))
    }

    @Test
    fun `asks for the typed name`() {
        val query = StringBuilder()
        serve(200, answer, query) {
            assertEquals(2, (it.search(" São Paulo & co ") as SearchState.Found).places.size)
        }
        assertEquals("name=S%C3%A3o+Paulo+%26+co&count=5&language=en&format=json", query.toString())
    }

    @Test
    fun errors() {
        serve(500, "{}") { assertEquals(SearchState.Failed, it.search("Hanoi")) }
        serve(200, "<html>") { assertEquals(SearchState.Failed, it.search("Hanoi")) }
        assertEquals(SearchState.Offline, CitySearch { false }.search("Hanoi"))
        // Unreachable while the phone has a network is not the phone being offline.
        assertEquals(SearchState.Failed, CitySearch("http://127.0.0.1:1/search") { true }.search("Hanoi"))
        var asked = 0
        // The network went away during the request.
        assertEquals(SearchState.Offline, CitySearch("http://127.0.0.1:1/search") { asked++ == 0 }.search("Hanoi"))
    }
}
