package dev.openfold

import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
internal data class OfflineCatalog(
    val projects: List<Project> = emptyList(),
    val sessions: Map<String, List<Session>> = emptyMap()
)

@Serializable
internal data class OfflineSession(val messages: List<Message>, val diffs: List<FileDiff> = emptyList())

internal class OfflineCache(private val root: File) {
    internal data class Ticket(val key: String, val revision: Long)

    private val lock = Mutex()
    private val revisions = ConcurrentHashMap<String, Long>()
    private val clearing = ConcurrentHashMap<String, Long>()
    private fun key(profile: Profile) = digest("${profile.id}\u0000${profile.address}")
    fun ticket(profile: Profile): Ticket {
        val key = key(profile)
        return Ticket(key, revisions[key] ?: 0L)
    }

    fun invalidate(profile: Profile): Ticket {
        val key = key(profile)
        val revision = revisions.merge(key, 1L, Long::plus) ?: 1L
        clearing[key] = revision
        return Ticket(key, revision)
    }

    suspend fun catalog(ticket: Ticket): OfflineCatalog = access {
        if (current(ticket)) read<OfflineCatalog>(catalogFile(ticket)) ?: OfflineCatalog() else OfflineCatalog()
    }

    suspend fun session(ticket: Ticket, id: String): OfflineSession? = access {
        if (current(ticket)) read<OfflineSession>(sessionFile(ticket, id)) else null
    }

    suspend fun saveCatalog(ticket: Ticket, projects: List<Project>, sessions: List<Session>) = access {
        if (current(ticket)) write(catalogFile(ticket), OfflineCatalog(projects, mapOf("all" to sessions)))
    }

    suspend fun hasSession(ticket: Ticket, id: String): Boolean = access {
        current(ticket) && sessionFile(ticket, id).exists()
    }

    suspend fun history(ticket: Ticket, id: String, snapshot: OfflineSession, replace: Boolean = true) = access {
        if (current(ticket)) {
            val file = sessionFile(ticket, id)
            if (replace || !file.exists()) write(file, snapshot)
        }
    }

    suspend fun bytes(profile: Profile): Long = access {
        File(root, key(profile)).walkTopDown().filter(File::isFile).sumOf(File::length)
    }

    suspend fun clear(ticket: Ticket): Boolean = access {
        try {
            File(root, ticket.key).deleteRecursively()
        } finally {
            clearing.remove(ticket.key, ticket.revision)
        }
    }

    private fun current(ticket: Ticket) =
        ticket.revision == (revisions[ticket.key] ?: 0L) && ticket.key !in clearing.keys
    private fun catalogFile(ticket: Ticket) = File(File(root, ticket.key), "catalog.json")
    private fun sessionFile(ticket: Ticket, id: String) = File(File(root, ticket.key), "session-${digest(id)}.json")

    private suspend fun <T> access(block: () -> T): T = withContext(Dispatchers.IO) {
        lock.withLock { block() }
    }

    private inline fun <reified T> read(file: File): T? = runCatching {
        json.decodeFromString<T>(AtomicFile(file).readFully().decodeToString())
    }.getOrNull()

    private inline fun <reified T> write(file: File, value: T) {
        val bytes = json.encodeToString(value).encodeToByteArray()
        val atom = AtomicFile(file)
        val output = atom.startWrite()
        try {
            output.write(bytes)
            atom.finishWrite(output)
        } catch (e: Exception) {
            atom.failWrite(output)
            throw e
        }
    }

    private fun digest(value: String): String =
        MessageDigest.getInstance("SHA-256").digest(value.encodeToByteArray()).joinToString("") { "%02x".format(it) }
}
