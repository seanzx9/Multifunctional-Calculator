package com.example.calculator.data

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilder
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException

class RepositoriesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun fileHistoryRepository_persistsLoadsSkipsMalformedAndClears() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val file = File(tempFolder.root, "history.txt")
        // Seed with legacy format + malformed lines
        file.writeText("7×8=56\nMALFORMED_LINE\n=no_expr\n2+2=4\n")

        val repo = FileHistoryRepository(file, ioDispatcher = dispatcher, maxEntries = 3)
        repo.load()
        assertEquals(2, repo.history.value.size)
        assertEquals("7×8", repo.history.value[0].expression)
        assertEquals("56", repo.history.value[0].answer)

        repo.add("9+1", "10")
        assertEquals(3, repo.history.value.size)
        assertEquals("9+1", repo.history.value[0].expression)

        // Cap enforced at maxEntries = 3
        repo.add("3×3", "9")
        assertEquals(3, repo.history.value.size)
        assertEquals("3×3", repo.history.value[0].expression)

        // Reload from disk verifies persistence format
        val reloaded = FileHistoryRepository(file, ioDispatcher = dispatcher, maxEntries = 3)
        reloaded.load()
        assertEquals(listOf("3×3", "9+1", "7×8"), reloaded.history.value.map { it.expression })

        repo.clear()
        assertTrue(repo.history.value.isEmpty())
    }

    @Test
    fun fileHistoryRepository_addBeforeLoadPreservesExistingEntries() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val file = File(tempFolder.root, "history.txt")
        file.writeText("7×8=56\n2+2=4\n")

        val repo = FileHistoryRepository(file, ioDispatcher = dispatcher, maxEntries = 10)
        repo.add("9+1", "10")

        assertEquals(listOf("9+1", "7×8", "2+2"), repo.history.value.map { it.expression })
        val reloaded = FileHistoryRepository(file, ioDispatcher = dispatcher, maxEntries = 10)
        reloaded.load()
        assertEquals(listOf("9+1", "7×8", "2+2"), reloaded.history.value.map { it.expression })
    }

    @Test
    fun fileHistoryRepository_loadBoundsMalformedLineScanAndLength() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val file = File(tempFolder.root, "history.txt")
        val content = buildString {
            repeat(250) { append("MALFORMED_LINE\n") }
            append("1+1=2\n")
        }
        file.writeText(content)

        val repo = FileHistoryRepository(file, ioDispatcher = dispatcher, maxEntries = 5)
        repo.load()
        assertTrue(repo.history.value.isEmpty())

        val oversizedLine = "1".repeat(3_000) + "=1\n2+3=5\n"
        file.writeText(oversizedLine)
        repo.load()
        assertEquals(listOf("2+3"), repo.history.value.map { it.expression })
    }

    @Test
    fun ecbCurrencyRatesRepository_fetchesCachesAndFallsBackOnOfflineError() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val cacheFile = File(tempFolder.root, "rates.txt")
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gesmes:Envelope xmlns:gesmes="http://www.gesmes.org/xml/2002-08-01" xmlns="http://www.ecb.int/vocabulary/2002-08-01/eurofxref">
                <Cube>
                    <Cube time="2026-12-28">
                        <Cube currency="USD" rate="1.085"/>
                        <Cube currency="GBP" rate="0.852"/>
                    </Cube>
                </Cube>
            </gesmes:Envelope>
        """.trimIndent()

        val successFetcher = object : EcbRatesFetcher {
            override suspend fun fetchDailyXml(): String = sampleXml
        }
        val repo = EcbCurrencyRatesRepository(cacheFile, successFetcher, ioDispatcher = dispatcher)
        repo.loadCachedAndRefresh()

        val state = repo.state.value
        assertTrue(state is CurrencyRatesState.Ready)
        assertFalse((state as CurrencyRatesState.Ready).isFromCache)
        assertEquals(BigDecimal("1.085"), state.rates["USD"])
        assertEquals(BigDecimal("0.852"), state.rates["GBP"])
        assertTrue(cacheFile.exists())

        // Offline repo should still expose cached rates via Error.cachedRates
        val failingFetcher = object : EcbRatesFetcher {
            override suspend fun fetchDailyXml(): String = throw IOException("No internet")
        }
        val offlineRepo = EcbCurrencyRatesRepository(cacheFile, failingFetcher, ioDispatcher = dispatcher)
        offlineRepo.loadCachedAndRefresh()

        val offlineState = offlineRepo.state.value
        assertTrue(offlineState is CurrencyRatesState.Error)
        assertEquals(BigDecimal("1.085"), offlineState.availableRates["USD"])
    }

    @Test
    fun ecbXmlParser_handlesAndroidStrictFactoryAndRejectsDoctype() {
        val sampleXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <gesmes:Envelope xmlns:gesmes="http://www.gesmes.org/xml/2002-08-01" xmlns="http://www.ecb.int/vocabulary/2002-08-01/eurofxref">
                <Cube>
                    <Cube time="2026-12-28">
                        <Cube currency="USD" rate="1.085"/>
                        <Cube currency="JPY" rate="162.4"/>
                    </Cube>
                </Cube>
            </gesmes:Envelope>
        """.trimIndent()

        // Simulates Android's Harmony DocumentBuilderFactoryImpl which throws on these calls.
        val androidLikeFactory = object : DocumentBuilderFactory() {
            private val delegate = DocumentBuilderFactory.newInstance()
            override fun newDocumentBuilder(): DocumentBuilder = delegate.newDocumentBuilder()
            override fun setAttribute(name: String, value: Any) = delegate.setAttribute(name, value)
            override fun getAttribute(name: String): Any = delegate.getAttribute(name)
            override fun setFeature(name: String, value: Boolean) {
                if (name == XMLConstants.FEATURE_SECURE_PROCESSING) {
                    throw ParserConfigurationException("Not supported on Android")
                }
                throw ParserConfigurationException("Unknown feature: $name")
            }
            override fun getFeature(name: String): Boolean = delegate.getFeature(name)
            override fun setXIncludeAware(state: Boolean) {
                throw UnsupportedOperationException("XInclude not supported on Android")
            }
        }

        val parsed = EcbXmlParser.parse(sampleXml, factory = androidLikeFactory)
        assertEquals(BigDecimal("1.085"), parsed["USD"])
        assertEquals(BigDecimal("162.4"), parsed["JPY"])

        val doctypeXml = "<!DOCTYPE foo [<!ENTITY xxe SYSTEM 'file:///etc/passwd'>]><Cube/>"
        var rejected = false
        try {
            EcbXmlParser.parse(doctypeXml)
        } catch (_: IOException) {
            rejected = true
        }
        assertTrue("Expected DOCTYPE payload to be rejected", rejected)
    }
}
