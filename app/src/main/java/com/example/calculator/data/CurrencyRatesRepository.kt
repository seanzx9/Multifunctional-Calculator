package com.example.calculator.data

import com.example.calculator.domain.convert.UnitDomainConverter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.File
import java.io.IOException
import java.io.StringReader
import java.math.BigDecimal
import java.util.concurrent.TimeUnit
import javax.xml.XMLConstants
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.parsers.ParserConfigurationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * State of ECB exchange rates. [availableRates] retains cached rates across [Ready] and [Error]
 * so currency conversions continue offline when a refresh fails.
 */
sealed interface CurrencyRatesState {
    val availableRates: Map<String, BigDecimal>

    data object Loading : CurrencyRatesState {
        override val availableRates: Map<String, BigDecimal> = emptyMap()
    }

    data class Ready(
        val rates: Map<String, BigDecimal>,
        val isFromCache: Boolean
    ) : CurrencyRatesState {
        override val availableRates: Map<String, BigDecimal> = rates
    }

    data class Error(
        val message: String,
        val cachedRates: Map<String, BigDecimal>
    ) : CurrencyRatesState {
        override val availableRates: Map<String, BigDecimal> = cachedRates
    }
}

interface EcbRatesFetcher {
    suspend fun fetchDailyXml(): String
}

/**
 * Fetches the daily ECB XML feed with bounded timeouts (10 s connect/read, 15 s call) and a
 * 256 KiB response size cap.
 */
class OkHttpEcbRatesFetcher(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val url: String = ECB_DAILY_RATES_URL
) : EcbRatesFetcher {
    override suspend fun fetchDailyXml(): String = suspendCancellableCoroutine { continuation ->
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/xml, text/xml;q=0.9, */*;q=0.8")
            .get()
            .build()
        val call = client.newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) {
                if (continuation.isActive) {
                    continuation.resumeWithException(e)
                }
            }

            override fun onResponse(call: Call, response: Response) {
                response.use { res ->
                    if (!continuation.isActive) return
                    try {
                        if (!res.isSuccessful) {
                            throw IOException("HTTP ${res.code} fetching ECB rates")
                        }
                        val body = res.body
                        val source = body.source()
                        source.request(MAX_RESPONSE_BYTES + 1)
                        if (source.buffer.size > MAX_RESPONSE_BYTES) {
                            throw IOException("ECB response exceeded $MAX_RESPONSE_BYTES bytes")
                        }
                        val text = body.string()
                        if (continuation.isActive) {
                            continuation.resume(text)
                        }
                    } catch (e: Exception) {
                        if (continuation.isActive) {
                            continuation.resumeWithException(e)
                        }
                    }
                }
            }
        })
    }

    companion object {
        const val ECB_DAILY_RATES_URL =
            "https://www.ecb.europa.eu/stats/eurofxref/eurofxref-daily.xml"
        private const val MAX_RESPONSE_BYTES = 256L * 1024L
    }
}

/**
 * Parses ECB `eurofxref-daily.xml` `<Cube>` elements into a map of currency code to EUR rate.
 * Rejects DOCTYPE/ENTITY declarations upfront and applies XXE-hardening flags best-effort because
 * Android's Harmony XML parser throws on several standard parser features.
 */
object EcbXmlParser {
    private val XXE_FEATURES = listOf(
        "http://apache.org/xml/features/disallow-doctype-decl" to true,
        "http://xml.org/sax/features/external-general-entities" to false,
        "http://xml.org/sax/features/external-parameter-entities" to false,
        "http://apache.org/xml/features/nonvalidating/load-external-dtd" to false
    )

    fun parse(
        xml: String,
        factory: DocumentBuilderFactory = DocumentBuilderFactory.newInstance()
    ): Map<String, BigDecimal> {
        if (xml.isBlank()) throw IOException("Empty XML payload")
        if (xml.contains("<!DOCTYPE", ignoreCase = true) || xml.contains("<!ENTITY", ignoreCase = true)) {
            throw IOException("Disallowed XML declaration")
        }
        factory.isValidating = false
        factory.isNamespaceAware = false
        // Android's Harmony XML parser rejects FEATURE_SECURE_PROCESSING, XXE flags, and XInclude.
        try {
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true)
        } catch (_: ParserConfigurationException) {
            // Unsupported on this runtime
        } catch (_: UnsupportedOperationException) {
            // Unsupported on this runtime
        }
        for (entry in XXE_FEATURES) {
            try {
                factory.setFeature(entry.first, entry.second)
            } catch (_: ParserConfigurationException) {
                // Unsupported optional parser flag on this runtime
            } catch (_: UnsupportedOperationException) {
                // Unsupported optional parser flag on this runtime
            }
        }
        try {
            factory.isXIncludeAware = false
        } catch (_: UnsupportedOperationException) {
            // Unsupported on this runtime
        }
        try {
            factory.isExpandEntityReferences = false
        } catch (_: UnsupportedOperationException) {
            // Unsupported on this runtime
        }
        val builder = factory.newDocumentBuilder()
        val doc = builder.parse(InputSource(StringReader(xml)))
        doc.documentElement.normalize()

        val nodes = doc.getElementsByTagName("Cube")
        val rates = LinkedHashMap<String, BigDecimal>()
        for (i in 0 until nodes.length) {
            val node = nodes.item(i)
            if (node.nodeType == Node.ELEMENT_NODE) {
                val element = node as Element
                val currency = element.getAttribute("currency").trim()
                val rateStr = element.getAttribute("rate").trim()
                if (currency.isNotEmpty() && rateStr.isNotEmpty()) {
                    val rate = rateStr.toBigDecimalOrNull()
                    if (rate != null && rate.signum() > 0) {
                        rates[currency] = rate
                    }
                }
            }
        }
        if (rates.isEmpty()) {
            throw IOException("No currency rates found in ECB XML")
        }
        return rates
    }
}

interface CurrencyRatesRepository {
    val state: StateFlow<CurrencyRatesState>
    suspend fun loadCachedAndRefresh()
    suspend fun refresh()
}

/**
 * File-cached ECB exchange-rate repository (`rates.txt`). Serializes disk and network access
 * with a [Mutex], emits cached rates immediately on startup before fetching, and writes cache
 * updates via a temporary file before replacing the target.
 */
class EcbCurrencyRatesRepository(
    private val cacheFile: File,
    private val fetcher: EcbRatesFetcher,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val onCacheError: (String, IOException) -> Unit = { _, _ -> },
    private val onFetchError: (String, Exception) -> Unit = { _, _ -> }
) : CurrencyRatesRepository {

    private val mutex = Mutex()
    private val _state = MutableStateFlow<CurrencyRatesState>(CurrencyRatesState.Loading)
    override val state: StateFlow<CurrencyRatesState> = _state.asStateFlow()

    override suspend fun loadCachedAndRefresh() {
        withContext(ioDispatcher) {
            mutex.withLock {
                val current = _state.value
                if (current is CurrencyRatesState.Loading) {
                    val cached = readCache()
                    if (cached.isNotEmpty()) {
                        _state.value = CurrencyRatesState.Ready(cached, isFromCache = true)
                    }
                }
                refreshLocked()
            }
        }
    }

    override suspend fun refresh() {
        withContext(ioDispatcher) {
            mutex.withLock {
                refreshLocked()
            }
        }
    }

    private suspend fun refreshLocked() {
        val existingCache = _state.value.availableRates.ifEmpty { readCache() }
        if (existingCache.isEmpty()) {
            _state.value = CurrencyRatesState.Loading
        }
        try {
            val xml = fetcher.fetchDailyXml()
            val parsed = EcbXmlParser.parse(xml)
            writeCache(parsed)
            _state.value = CurrencyRatesState.Ready(parsed, isFromCache = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onFetchError("Failed to fetch or parse ECB currency rates", e)
            _state.value = CurrencyRatesState.Error(
                message = e.message ?: "Could not load currency rates",
                cachedRates = existingCache
            )
        }
    }

    private fun readCache(): Map<String, BigDecimal> {
        if (!cacheFile.exists()) return emptyMap()
        return try {
            cacheFile.bufferedReader(Charsets.UTF_8).use { reader ->
                UnitDomainConverter.parseRates(reader)
            }
        } catch (e: IOException) {
            onCacheError("Failed to read saved currency rates", e)
            emptyMap()
        }
    }

    private fun writeCache(rates: Map<String, BigDecimal>) {
        val tmpFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
        try {
            cacheFile.parentFile?.mkdirs()
            tmpFile.writeText(UnitDomainConverter.serializeRates(rates), Charsets.UTF_8)
            if (!tmpFile.renameTo(cacheFile)) {
                tmpFile.copyTo(cacheFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (e: IOException) {
            tmpFile.delete()
            onCacheError("Failed to save currency rates cache", e)
        }
    }
}
