package com.kharcha.app.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kharcha.app.BuildConfig
import com.kharcha.app.data.KharchaDb
import com.kharcha.app.data.Loan
import com.kharcha.app.data.Repo
import com.kharcha.app.data.Txn
import com.kharcha.app.reminder.Reminders
import com.kharcha.app.widget.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.OffsetDateTime
import java.util.concurrent.TimeUnit

/**
 * Your Supabase project. The address and key can be baked into the app from local.properties at build time,
 * or typed into the Account screen on the phone (kept only on this phone). A baked-in project wins.
 */
object Cloud {
    @Volatile private var typedUrl = ""
    @Volatile private var typedKey = ""

    fun load(c: Context) {
        val p = c.getSharedPreferences("cloud", Context.MODE_PRIVATE)
        typedUrl = p.getString("url", "") ?: ""
        typedKey = p.getString("key", "") ?: ""
    }

    fun save(c: Context, url: String, key: String) {
        c.getSharedPreferences("cloud", Context.MODE_PRIVATE).edit().putString("url", url.trim()).putString("key", key.trim()).apply()
        load(c)
    }

    val url: String get() = BuildConfig.SUPABASE_URL.ifBlank { typedUrl }.trim().trimEnd('/')
    private val key: String get() = BuildConfig.SUPABASE_ANON_KEY.ifBlank { typedKey }.trim()
    val configured: Boolean get() = url.startsWith("https://") && key.isNotBlank()

    /** Tries an address and key before saving them. Returns null when they work, or a plain-words problem. */
    fun check(url: String, key: String): String? {
        val u = url.trim().trimEnd('/')
        if (!u.startsWith("https://")) return "The address must start with https://"
        if (key.isBlank()) return "Paste the anon / publishable key."
        return try {
            val r = http("GET", "$u/auth/v1/settings", mapOf("apikey" to key.trim()))
            when {
                r.code in 200..299 -> null
                r.code == 401 || r.code == 403 -> "That key was not accepted. Use the anon or publishable key from Project Settings, API."
                else -> "Could not use that address (code ${r.code}). Check the Project URL."
            }
        } catch (e: IOException) {
            "Could not reach that address. Check the URL and your internet."
        }
    }

    /** Before sign-in only the public key is sent; afterwards the person's own session token is added. */
    fun headers(token: String? = null): Map<String, String> =
        if (token == null) mapOf("apikey" to key) else mapOf("apikey" to key, "Authorization" to "Bearer $token")
}

class AuthResult(val ok: Boolean, val message: String?)

data class Session(val access: String, val refresh: String, val expiresAtSec: Long, val userId: String, val email: String)

class ApiError(val code: Int, message: String) : Exception(message)

private class HttpResult(val code: Int, val body: String)

private fun http(method: String, url: String, headers: Map<String, String>, body: String? = null): HttpResult {
    val c = URL(url).openConnection() as HttpURLConnection
    try {
        c.requestMethod = method
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
        if (body != null) {
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        val code = c.responseCode
        val stream = if (code in 200..299) c.inputStream else c.errorStream
        val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
        return HttpResult(code, text)
    } finally {
        c.disconnect()
    }
}

/** Sign-in with email and password, using Supabase's REST sign-in endpoints. */
object Auth {
    private fun prefs(c: Context) = c.getSharedPreferences("supabase", Context.MODE_PRIVATE)

    fun session(c: Context): Session? {
        val p = prefs(c)
        val access = p.getString("access", null) ?: return null
        return Session(
            access, p.getString("refresh", "") ?: "", p.getLong("expires", 0L),
            p.getString("user", "") ?: "", p.getString("email", "") ?: "",
        )
    }

    private fun save(c: Context, s: Session) {
        prefs(c).edit().putString("access", s.access).putString("refresh", s.refresh)
            .putLong("expires", s.expiresAtSec).putString("user", s.userId).putString("email", s.email).apply()
    }

    fun signOut(c: Context) { prefs(c).edit().clear().apply() }

    private fun parse(json: JSONObject, fallbackEmail: String): Session? {
        val access = json.optString("access_token")
        if (access.isEmpty()) return null
        val user = json.optJSONObject("user")
        return Session(
            access = access,
            refresh = json.optString("refresh_token"),
            expiresAtSec = System.currentTimeMillis() / 1000 + json.optLong("expires_in", 3600),
            userId = user?.optString("id").orEmpty(),
            email = user?.optString("email")?.takeIf { it.isNotBlank() } ?: fallbackEmail,
        )
    }

    private fun errorOf(r: HttpResult): String {
        val j = runCatching { JSONObject(r.body) }.getOrNull()
        val msg = j?.let { listOf("msg", "error_description", "message").map { k -> it.optString(k) }.firstOrNull { s -> s.isNotBlank() } }
        return msg ?: "Something went wrong (code ${r.code})."
    }

    private fun credentials(email: String, password: String) =
        JSONObject().put("email", email).put("password", password).toString()

    fun signIn(c: Context, email: String, password: String): AuthResult = try {
        val r = http("POST", "${Cloud.url}/auth/v1/token?grant_type=password", Cloud.headers(), credentials(email, password))
        val s = if (r.code in 200..299) parse(JSONObject(r.body), email) else null
        if (s != null) { save(c, s); AuthResult(true, null) } else AuthResult(false, errorOf(r))
    } catch (e: IOException) {
        AuthResult(false, "No connection. Check your internet and try again.")
    }

    fun signUp(c: Context, email: String, password: String): AuthResult = try {
        val r = http("POST", "${Cloud.url}/auth/v1/signup", Cloud.headers(), credentials(email, password))
        if (r.code !in 200..299) {
            AuthResult(false, errorOf(r))
        } else {
            val s = parse(JSONObject(r.body), email)
            if (s != null) {
                save(c, s); AuthResult(true, null)
            } else {
                AuthResult(false, "Account created. Open the email we sent, confirm your address, then sign in.")
            }
        }
    } catch (e: IOException) {
        AuthResult(false, "No connection. Check your internet and try again.")
    }

    /** A session that is valid for at least another minute, refreshing it if needed. Null if signed out. */
    fun fresh(c: Context): Session? {
        val s = session(c) ?: return null
        if (s.expiresAtSec - 60 > System.currentTimeMillis() / 1000) return s
        val body = JSONObject().put("refresh_token", s.refresh).toString()
        val r = http("POST", "${Cloud.url}/auth/v1/token?grant_type=refresh_token", Cloud.headers(), body)
        if (r.code in 200..299) {
            val n = parse(JSONObject(r.body), s.email)
            if (n != null) { save(c, n); return n }
        }
        if (r.code in 400..403) signOut(c) // the refresh token is no longer valid
        return null
    }
}

/**
 * Keeps this phone's database and the online copy the same.
 * The phone's database is always the one the app reads, so everything works offline; changes are
 * uploaded and other devices' changes are downloaded in the background. If the same row was changed on
 * two devices, the newest change wins.
 */
object Sync {
    data class Status(val email: String? = null, val lastSyncMs: Long = 0L, val busy: Boolean = false, val error: String? = null)
    enum class Outcome { OK, SKIPPED, RETRY }

    val status = MutableStateFlow(Status())
    /** Goes up whenever a download changed the budget or categories, so the screens reload them. */
    val settingsTick = MutableStateFlow(0)

    private val lock = Mutex()
    private fun prefs(c: Context) = c.getSharedPreferences("sync", Context.MODE_PRIVATE)

    fun init(c: Context) {
        Cloud.load(c)
        val s = Auth.session(c)
        status.value = Status(email = s?.email, lastSyncMs = prefs(c).getLong("last_sync", 0L))
    }

    fun active(c: Context): Boolean { Cloud.load(c); return Cloud.configured && Auth.session(c) != null }

    private val needsNetwork = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Ask for a sync soon (changes are batched for a couple of seconds). Does nothing when signed out. */
    fun request(c: Context) {
        if (!active(c)) return
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(needsNetwork)
            .setInitialDelay(2, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(c).enqueueUniqueWork("sync", ExistingWorkPolicy.APPEND_OR_REPLACE, req)
    }

    fun schedulePeriodic(c: Context) {
        if (!active(c)) return
        val req = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS).setConstraints(needsNetwork).build()
        WorkManager.getInstance(c).enqueueUniquePeriodicWork("sync-periodic", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun signOut(c: Context) {
        Auth.signOut(c)
        WorkManager.getInstance(c).cancelUniqueWork("sync")
        WorkManager.getInstance(c).cancelUniqueWork("sync-periodic")
        status.value = Status(lastSyncMs = prefs(c).getLong("last_sync", 0L))
    }

    suspend fun afterSignIn(c: Context) {
        status.value = Status(email = Auth.session(c)?.email, lastSyncMs = prefs(c).getLong("last_sync", 0L))
        // Upload this phone's budget and categories, but only if they were ever changed, so a new
        // phone with default settings never overwrites the ones already saved online.
        if (Repo.hasCustomSettings(c)) Repo.touchSettings(c)
        schedulePeriodic(c)
        run(c)
    }

    // ---- JSON <-> rows ----

    private fun txnJson(t: Txn, user: String) = JSONObject()
        .put("uid", t.uid).put("user_id", user).put("paise", t.paise).put("category", t.category)
        .put("note", t.note).put("ts", t.ts).put("updated_at", t.updatedAt).put("deleted", t.deleted).put("cash", t.cash)

    private fun loanJson(l: Loan, user: String) = JSONObject()
        .put("uid", l.uid).put("user_id", user).put("name", l.name).put("paise", l.paise).put("note", l.note)
        .put("created_ts", l.createdTs)
        .put("due_ts", l.dueTs ?: JSONObject.NULL).put("settled_ts", l.settledTs ?: JSONObject.NULL)
        .put("updated_at", l.updatedAt).put("deleted", l.deleted).put("phone", l.phone)

    private fun JSONObject.longOrNull(k: String): Long? = if (isNull(k)) null else getLong(k)

    // ---- Running a sync ----

    suspend fun run(c: Context): Outcome = withContext(Dispatchers.IO) {
        Cloud.load(c)
        if (!Cloud.configured) return@withContext Outcome.SKIPPED
        lock.withLock {
            try {
                val s = Auth.fresh(c)
                if (s == null) {
                    status.update { it.copy(email = null, busy = false, error = if (Auth.session(c) == null && it.email != null) "Signed out. Please sign in again." else null) }
                    return@withLock Outcome.SKIPPED
                }
                status.update { it.copy(email = s.email, busy = true, error = null) }

                // Download first so that a newer change from another device wins over an older local edit,
                // then upload whatever is still waiting.
                pullTxns(c, s); pullLoans(c, s); pullSettings(c, s)
                pushTxns(c, s); pushLoans(c, s); pushSettings(c, s)

                val now = System.currentTimeMillis()
                prefs(c).edit().putLong("last_sync", now).apply()
                status.update { it.copy(busy = false, lastSyncMs = now, error = null) }
                Widgets.refresh(c)
                Outcome.OK
            } catch (e: ApiError) {
                status.update { it.copy(busy = false, error = if (e.code in 401..403) "Sign in again to keep syncing." else "Sync failed: ${e.message}") }
                if (e.code in 401..403) Outcome.SKIPPED else Outcome.RETRY
            } catch (e: IOException) {
                status.update { it.copy(busy = false, error = "No connection. Your entries are safe on this phone and will sync later.") }
                Outcome.RETRY
            } catch (e: Exception) {
                status.update { it.copy(busy = false, error = "Sync failed: ${e.message}") }
                Outcome.SKIPPED
            }
        }
    }

    private fun rest(path: String) = "${Cloud.url}/rest/v1/$path"

    private fun checked(r: HttpResult): String {
        if (r.code !in 200..299) throw ApiError(r.code, r.body.take(160).ifBlank { "code ${r.code}" })
        return r.body
    }

    private fun post(s: Session, table: String, conflict: String, rows: JSONArray) {
        val headers = Cloud.headers(s.access) + ("Prefer" to "resolution=merge-duplicates,return=minimal")
        checked(http("POST", rest("$table?on_conflict=$conflict"), headers, rows.toString()))
    }

    private suspend fun pushTxns(c: Context, s: Session) {
        val dao = KharchaDb.get(c).dao()
        for (batch in dao.dirtyRows().chunked(200)) {
            post(s, "txns", "uid", JSONArray().apply { batch.forEach { put(txnJson(it, s.userId)) } })
            batch.forEach { dao.markClean(it.uid, it.updatedAt) }
        }
    }

    private suspend fun pushLoans(c: Context, s: Session) {
        val dao = KharchaDb.get(c).loans()
        for (batch in dao.dirtyRows().chunked(200)) {
            post(s, "loans", "uid", JSONArray().apply { batch.forEach { put(loanJson(it, s.userId)) } })
            batch.forEach { dao.markClean(it.uid, it.updatedAt) }
        }
    }

    private fun pushSettings(c: Context, s: Session) {
        if (!Repo.settingsDirty(c)) return
        val stamp = Repo.settingsUpdatedAt(c)
        val data = JSONObject()
            .put("budget", Repo.budget(c))
            .put("custom_exp", JSONArray(Repo.customCats(c, "exp")))
            .put("custom_inc", JSONArray(Repo.customCats(c, "inc")))
        val row = JSONObject().put("user_id", s.userId).put("data", data).put("updated_at", stamp)
        post(s, "settings", "user_id", JSONArray().put(row))
        if (Repo.settingsUpdatedAt(c) == stamp) Repo.markSettingsClean(c)
    }

    /**
     * Downloads rows changed since the last sync. Each row's `synced_at` is stamped by the server, so the
     * watermark is not affected by wrong phone clocks. A few minutes of overlap is re-downloaded on purpose;
     * merging is safe to repeat.
     */
    private suspend fun pull(c: Context, s: Session, table: String, merge: suspend (JSONObject) -> Unit) {
        val key = "wm_${table}_${s.userId}"
        var watermark = prefs(c).getLong(key, 0L)
        var since = Instant.ofEpochMilli((watermark - 5 * 60_000L).coerceAtLeast(0L)).toString()
        var pages = 0
        while (pages++ < 200) {
            val body = checked(http("GET", rest("$table?select=*&synced_at=gt.$since&order=synced_at.asc&limit=500"), Cloud.headers(s.access)))
            val rows = JSONArray(body)
            var last: String? = null
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                merge(row)
                last = row.optString("synced_at").ifBlank { null }
                last?.let { watermark = maxOf(watermark, OffsetDateTime.parse(it).toInstant().toEpochMilli()) }
            }
            if (rows.length() < 500 || last == null) break
            since = Instant.ofEpochMilli(OffsetDateTime.parse(last).toInstant().toEpochMilli()).toString()
        }
        prefs(c).edit().putLong(key, watermark).apply()
    }

    private suspend fun pullTxns(c: Context, s: Session) {
        val dao = KharchaDb.get(c).dao()
        pull(c, s, "txns") { j ->
            val local = dao.byUid(j.getString("uid"))
            val remote = Txn(
                id = local?.id ?: 0, paise = j.getLong("paise"), category = j.getString("category"),
                note = j.optString("note"), ts = j.getLong("ts"), uid = j.getString("uid"),
                updatedAt = j.getLong("updated_at"), deleted = j.optBoolean("deleted"), dirty = false, cash = j.optBoolean("cash"),
            )
            when {
                local == null -> dao.insert(remote)
                remote.updatedAt >= local.updatedAt -> dao.update(remote)
            }
        }
    }

    private suspend fun pullLoans(c: Context, s: Session) {
        val dao = KharchaDb.get(c).loans()
        pull(c, s, "loans") { j ->
            val local = dao.byUid(j.getString("uid"))
            val remote = Loan(
                id = local?.id ?: 0, name = j.getString("name"), paise = j.getLong("paise"), note = j.optString("note"),
                createdTs = j.getLong("created_ts"), dueTs = j.longOrNull("due_ts"), settledTs = j.longOrNull("settled_ts"),
                uid = j.getString("uid"), updatedAt = j.getLong("updated_at"), deleted = j.optBoolean("deleted"), dirty = false,
                phone = j.optString("phone"),
            )
            val changed = when {
                local == null -> { dao.insert(remote); true }
                remote.updatedAt >= local.updatedAt -> { dao.update(remote); true }
                else -> false
            }
            if (changed) {
                // A loan made on another device needs its "collect your money" reminder on this one too.
                val saved = dao.byUid(remote.uid) ?: return@pull
                val due = saved.dueTs
                if (saved.deleted || saved.settledTs != null) Reminders.cancel(c, saved.id)
                else if (due != null && due > System.currentTimeMillis()) Reminders.schedule(c, saved.id, due)
            }
        }
    }

    private suspend fun pullSettings(c: Context, s: Session) {
        val body = checked(http("GET", rest("settings?select=*&user_id=eq.${s.userId}"), Cloud.headers(s.access)))
        val rows = JSONArray(body)
        if (rows.length() == 0) return
        val row = rows.getJSONObject(0)
        val remoteStamp = row.getLong("updated_at")
        if (remoteStamp <= Repo.settingsUpdatedAt(c)) return
        val data = row.getJSONObject("data")
        fun list(k: String) = data.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
        Repo.applyRemoteSettings(c, data.optLong("budget", Repo.DEFAULT_BUDGET), list("custom_exp"), list("custom_inc"), remoteStamp)
        settingsTick.update { it + 1 }
    }
}

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = when (Sync.run(applicationContext)) {
        Sync.Outcome.OK, Sync.Outcome.SKIPPED -> Result.success()
        Sync.Outcome.RETRY -> Result.retry()
    }
}
