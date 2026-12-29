package com.example.calculator.data

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

/**
 * Persisted scientific calculator entry shown in the history bottom sheet.
 */
data class HistoryEntry(
    val id: Long,
    val expression: String,
    val answer: String
)

interface HistoryRepository {
    val history: StateFlow<List<HistoryEntry>>
    suspend fun load()
    suspend fun add(expression: String, answer: String)
    suspend fun clear()
}

/**
 * File-backed history store preserving the `expression=answer` format in `history.txt`.
 * Keeps the newest [maxEntries] entries, strips line breaks so each entry stays on one line,
 * and replaces `history.txt` via a temporary file after serializing writes with a [Mutex].
 */
class FileHistoryRepository(
    private val historyFile: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val maxEntries: Int = 50,
    private val onIoError: (String, IOException) -> Unit = { _, _ -> }
) : HistoryRepository {

    private val mutex = Mutex()
    private var isLoaded = false
    private val idGenerator = AtomicLong(1L)
    private val _history = MutableStateFlow<List<HistoryEntry>>(emptyList())
    override val history: StateFlow<List<HistoryEntry>> = _history.asStateFlow()

    override suspend fun load() {
        withContext(ioDispatcher) {
            mutex.withLock {
                _history.value = readEntriesFromDisk()
                isLoaded = true
            }
        }
    }

    override suspend fun add(expression: String, answer: String) {
        val cleanExpr = expression.replace("\n", "").replace("\r", "").trim()
        val cleanAns = answer.replace("\n", "").replace("\r", "").trim()
        if (cleanExpr.isEmpty() || cleanAns.isEmpty()) return

        withContext(ioDispatcher) {
            mutex.withLock {
                if (!isLoaded) {
                    _history.value = readEntriesFromDisk()
                    isLoaded = true
                }
                val entry = HistoryEntry(
                    id = idGenerator.getAndIncrement(),
                    expression = cleanExpr,
                    answer = cleanAns
                )
                val updated = (listOf(entry) + _history.value).take(maxEntries)
                writeEntriesToDisk(updated)
                _history.value = updated
            }
        }
    }

    override suspend fun clear() {
        withContext(ioDispatcher) {
            mutex.withLock {
                writeEntriesToDisk(emptyList())
                _history.value = emptyList()
                isLoaded = true
            }
        }
    }

    private fun readEntriesFromDisk(): List<HistoryEntry> {
        if (!historyFile.exists()) return emptyList()
        val maxScanLines = maxOf(maxEntries * 4, 200)
        return try {
            historyFile.bufferedReader(Charsets.UTF_8).useLines { lines ->
                lines.take(maxScanLines).mapNotNull { line ->
                    if (line.length > MAX_LINE_LENGTH) return@mapNotNull null
                    val eqIndex = line.lastIndexOf('=')
                    if (eqIndex <= 0 || eqIndex >= line.lastIndex) {
                        null
                    } else {
                        val expr = line.substring(0, eqIndex).trim()
                        val ans = line.substring(eqIndex + 1).trim()
                        if (expr.isEmpty() || ans.isEmpty()) {
                            null
                        } else {
                            HistoryEntry(
                                id = idGenerator.getAndIncrement(),
                                expression = expr,
                                answer = ans
                            )
                        }
                    }
                }.take(maxEntries).toList()
            }
        } catch (e: IOException) {
            onIoError("Failed to read calculation history", e)
            emptyList()
        }
    }

    private fun writeEntriesToDisk(entries: List<HistoryEntry>) {
        val tmpFile = File(historyFile.parentFile, "${historyFile.name}.tmp")
        try {
            historyFile.parentFile?.mkdirs()
            tmpFile.bufferedWriter(Charsets.UTF_8).use { writer ->
                for (entry in entries) {
                    writer.write("${entry.expression}=${entry.answer}\n")
                }
            }
            if (!tmpFile.renameTo(historyFile)) {
                tmpFile.copyTo(historyFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (e: IOException) {
            tmpFile.delete()
            onIoError("Failed to save calculation history", e)
        }
    }

    private companion object {
        const val MAX_LINE_LENGTH = 2_048
    }
}
