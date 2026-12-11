package com.rehab2.calls

import android.net.Uri
import com.rehab2.settings.L10n
import org.json.JSONObject

object CallInvitationLink {
    fun create(response: JSONObject, language: String): String {
        val invite = response.getString("invite")
        require(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}").matches(invite))
        val query = if (response.optInt("localizedPages") >= 1 && language in L10n.supported()) "?lang=" + Uri.encode(language) else ""
        return "https://novarehab-backend.onrender.com/call$query#$invite"
    }
}
