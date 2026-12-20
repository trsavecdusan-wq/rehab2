package com.rehab2
import android.os.Bundle
import android.content.Intent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.LiveBackend
import org.json.JSONObject

class CallPairActivity:com.rehab2.settings.LocalizedActivity(){
    private lateinit var field:EditText
    private val scanner=registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()){ result->
        if(result.resultCode==RESULT_OK){
            val value=com.rehab2.calls.CallInstallHandoff.code(result.data?.getStringExtra("value").orEmpty())
            if(value!=null && ::field.isInitialized)field.setText(value)
            else Toast.makeText(this,t("invalid"),Toast.LENGTH_LONG).show()
        }
    }
    private fun t(key:String)=com.rehab2.settings.L10n.uiText(this,"call.pair.$key")
    override fun onCreate(b:Bundle?){super.onCreate(b)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        // An external invitation must never replace a confirmed patient.
        if(com.rehab2.calls.CallNetwork.peer(this)){
            startActivity(Intent(this,CallPhoneActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            finish();return
        }
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,24,24,24)};setContentView(root)
        root.addView(TextView(this).apply{text=t("intro");textSize=20f})
        val input=EditText(this).apply{hint=t("invitation");isSaveEnabled=false;setText(com.rehab2.calls.CallInstallHandoff.code(intent.dataString.orEmpty()).orEmpty())};root.addView(input)
        val personalInvite=input.text.toString().matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}"))
        field=input
        if(personalInvite)input.visibility=android.view.View.GONE
        else root.addView(Button(this).apply{
            text=com.rehab2.settings.L10n.uiText(this@CallPairActivity,"workspace.scan")
            setOnClickListener{scanner.launch(Intent(this@CallPairActivity,com.rehab2.workspace.InvitationReader::class.java))}
        })
        root.addView(TextView(this).apply{text=t(if(personalInvite)"ready" else "open")})
        val status=TextView(this);root.addView(status)
        root.addView(Button(this).apply{text=t("connect");setOnClickListener{
            val raw=input.text.toString().trim();val code=com.rehab2.calls.CallInstallHandoff.code(raw)?:raw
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
