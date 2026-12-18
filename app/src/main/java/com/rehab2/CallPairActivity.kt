package com.rehab2
import android.os.Bundle
import android.content.Intent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.LiveBackend
import org.json.JSONObject

class CallPairActivity:com.rehab2.settings.LocalizedActivity(){
    private fun t(key:String)=com.rehab2.settings.L10n.uiText(this,"call.pair.$key")
    override fun onCreate(b:Bundle?){super.onCreate(b)
        // An external invitation must never replace a confirmed patient.
        if(com.rehab2.calls.CallNetwork.peer(this)){
            startActivity(Intent(this,CallPhoneActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish();return
        }
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,24,24,24)};setContentView(root)
        root.addView(TextView(this).apply{text=t("intro");textSize=20f})
        val input=EditText(this).apply{hint=t("invitation");setText(intent.data?.getQueryParameter("invite").orEmpty())};root.addView(input)
        val personalInvite=input.text.toString().matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}"))
        if(personalInvite)input.visibility=android.view.View.GONE
        root.addView(TextView(this).apply{text=t(if(personalInvite)"ready" else "open")})
        val status=TextView(this);root.addView(status)
        root.addView(Button(this).apply{text=t("connect");setOnClickListener{
            val raw=input.text.toString().trim();val code=if(raw.contains('#'))raw.substringAfter('#') else raw
            if(!code.matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}"))){status.text=t("invalid");return@setOnClickListener}
            // Never replace an already configured patient backend from an external link.
            if(LiveBackend.url(this@CallPairActivity).isNotBlank()&&!com.rehab2.calls.CallNetwork.peer(this@CallPairActivity)){status.text=t("patientDevice");return@setOnClickListener}
            isEnabled=false
            Thread {

                val result=runCatching {
                    check(!com.rehab2.calls.CallNetwork.peer(this@CallPairActivity))
                    val secret=com.rehab2.calls.CallPairPending.secret(this@CallPairActivity,code)
                    val token=code.substringBefore('.')+"."+secret
                    val response=runCatching{com.rehab2.calls.CallNetwork.pairRequest(token,"claim",JSONObject().put("invite",code).put("secret",secret))}
                        .getOrElse{com.rehab2.calls.CallNetwork.pairRequest(token,"status",JSONObject())}
                    LiveBackend.save(this@CallPairActivity,"https://novarehab-backend.onrender.com",token)
                    com.rehab2.calls.CallIdentity.remember(this@CallPairActivity,response)
                    check(getSharedPreferences("call_role",MODE_PRIVATE).edit().putBoolean("peer",true).putString("language",response.optString("language","sl")).commit())
                    com.rehab2.calls.CallPairPending.clear(this@CallPairActivity);response
                }
                runOnUiThread{isEnabled=true;if(result.isSuccess){com.rehab2.calls.CallInstallHandoff.completed(this@CallPairActivity,code);status.text=com.rehab2.settings.L10n.uiText(this@CallPairActivity,"call.pair.code","code" to result.getOrThrow().getString("confirmation"));startActivity(Intent(this@CallPairActivity,CallPhoneActivity::class.java));finish()}else status.text=t("failed")}
            }.start()
        }})
        if(personalInvite && b==null)root.getChildAt(root.childCount-1).post{root.getChildAt(root.childCount-1).performClick()}
    }
}
