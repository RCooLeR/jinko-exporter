package com.rcooler.jinkoequalizer

import android.app.Application
import android.net.Uri
import android.util.AtomicFile
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

class EqualizerViewModel(application: Application) : AndroidViewModel(application) {
    var journal by mutableStateOf(Journal())
        private set
    var ready by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var fetching by mutableStateOf(false)
        private set
    var reading by mutableStateOf<BridgeReading?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var pendingImport by mutableStateOf<Journal?>(null)
        private set
    var notice by mutableStateOf<String?>(null)
        private set
    var restoreToken by mutableStateOf<String?>(null)
        private set
    private var fetchGeneration = 0
    private var fetchJob: Job? = null
    private val file = AtomicFile(File(application.filesDir, "journal.json"))

    init {
        viewModelScope.launch {
            try {
                journal = withContext(Dispatchers.IO) {
                    if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists())
                        JournalCodec.decode(file.openRead().use { it.readBounded(JournalCodec.MAX_BYTES).toString(Charsets.UTF_8) })
                    else Journal(bridgeUrl = BuildConfig.DEFAULT_BRIDGE_URL)
                }
                ready = true
            } catch (_: Exception) {
                error = application.getString(R.string.load_failed)
            }
        }
    }

    fun dismissMessage() { error = null; notice = null }
    fun clearReading() {
        fetchGeneration++
        fetchJob?.cancel()
        fetching = false
        reading = null
    }

    fun update(next: Journal, onSaved: () -> Unit = {}) {
        if (!ready || busy) return
        busy = true
        viewModelScope.launch {
            try {
                persist(next)
                if (next.bridgeUrl != journal.bridgeUrl) clearReading()
                journal = next
                onSaved()
            } catch (_: Exception) {
                error = getApplication<Application>().getString(R.string.save_failed)
            } finally { busy = false }
        }
    }

    fun save(record: Measurement, onSaved: () -> Unit) {
        record.validate()
        update(journal.copy(measurements = journal.measurements.filterNot { it.id == record.id } + record), onSaved)
    }

    fun fetch() {
        if (fetching) return
        reading = null
        fetching = true
        val generation = ++fetchGeneration
        val url = journal.bridgeUrl
        fetchJob = viewModelScope.launch {
            try {
                val result = withContext(Dispatchers.IO) { BridgeClient.fetch(url) }
                if (generation == fetchGeneration) reading = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                if (generation == fetchGeneration) error = e.message
            } catch (_: Exception) {
                if (generation == fetchGeneration) error = getApplication<Application>().getString(R.string.fetch_failed)
            } finally { if (generation == fetchGeneration) fetching = false }
        }
    }

    fun export(uri: Uri, csv: Boolean) {
        val snapshot = journal
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val text = if (csv) JournalCodec.csv(snapshot) else JournalCodec.encode(snapshot)
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("No output stream")
                    stream.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                }
                notice = getApplication<Application>().getString(R.string.export_saved)
            } catch (_: Exception) { error = getApplication<Application>().getString(R.string.export_failed) }
        }
    }

    fun inspectImport(uri: Uri) {
        viewModelScope.launch {
            try {
                pendingImport = withContext(Dispatchers.IO) {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: throw IOException("No input stream")
                    val bytes = stream.use { it.readBounded(JournalCodec.MAX_BYTES) }
                    require(bytes.size <= JournalCodec.MAX_BYTES)
                    JournalCodec.decode(bytes.toString(Charsets.UTF_8))
                }
            } catch (_: Exception) { error = getApplication<Application>().getString(R.string.import_failed) }
        }
    }

    fun cancelImport() { pendingImport = null }
    fun restoreImport() {
        val imported = pendingImport ?: return
        if (busy) return
        busy = true
        viewModelScope.launch {
            try {
                persist(imported)
                clearReading()
                journal = imported
                restoreToken = java.util.UUID.randomUUID().toString()
                ready = true
                pendingImport = null
                error = null
            } catch (_: Exception) { error = getApplication<Application>().getString(R.string.save_failed) }
            finally { busy = false }
        }
    }

    private suspend fun persist(next: Journal) = withContext(Dispatchers.IO) {
        val bytes = JournalCodec.encode(next).toByteArray(Charsets.UTF_8)
        require(bytes.size <= JournalCodec.MAX_BYTES)
        val stream = file.startWrite()
        try {
            stream.write(bytes)
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
