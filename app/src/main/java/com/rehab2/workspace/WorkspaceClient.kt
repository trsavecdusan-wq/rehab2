package com.rehab2.workspace

import android.content.Context
import com.rehab2.aac.LiveBackend
import com.rehab2.calls.CallContactStore
import com.rehab2.recovery.StartupRecovery
import org.json.JSONObject

/** One authenticated binding. Never persist an active scope or send an asserted role. */
internal class WorkspaceClient(context: Context) {
    private val app = context.applicationContext
    private val revision = LiveBackend.bindingRevision()
    private val origin = LiveBackend.url(app)
    val local = CallContactStore.patient(app)

    fun current() = WorkspaceActivity.available(app) &&
        revision == LiveBackend.bindingRevision() && local == CallContactStore.patient(app)

    fun send(scope: String, action: String, body: JSONObject = JSONObject()): JSONObject {
        check(current() && action in actions)
        val data = JSONObject(body.toString()).put("scope", scope)
        if (action in setOf("menu","profiles","request","joinLink","inbox","reply")) data.put("localProfile", local)
        val result = LiveBackend.request(app, "/v1/workspace/$action", data,
            track = false, boundOrigin = origin)
        check(current())
        return result
    }

    companion object {
        private val actions = setOf("profiles","dashboard","respond","stats","menu","request",
            "status","ice","signal","poll","end","consent","devices","rename","revoke",
            "subscribe","notice","selectLocal","issueLink","joinLink","propose","reply","inbox")
        fun available(context: Context): Boolean {
            if (!com.rehab2.BuildConfig.DEBUG || StartupRecovery.needed(context) ||
                StartupRecovery.isolated(context)) return false
            val url = LiveBackend.url(context)
            val host = android.net.Uri.parse(url).host ?: return false
            return url.startsWith("https://") &&
                !host.trimEnd('.').equals(android.net.Uri.parse(LiveBackend.CALL_SERVER).host, true)
        }
    }
}
