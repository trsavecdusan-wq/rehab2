package com.rehab2
import android.os.Bundle
import android.content.Intent
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import com.rehab2.aac.LiveBackend
import org.json.JSONObject

class CallPairActivity:com.rehab2.settings.LocalizedActivity(){
    override fun onCreate(b:Bundle?){super.onCreate(b)
        val root=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,24,24,24)};setContentView(root)
        root.addView(TextView(this).apply{text="POVEŽI TELEFON / ПІДКЛЮЧИТИ ТЕЛЕФОН\nOdprite osebno povabilo s pacientove tablice. Skrbnik z novim povabilom že odobri povezavo. Kamera in mikrofon se vključita šele ob sprejetem klicu.";textSize=20f})
        val input=EditText(this).apply{hint="Povabilo / Запрошення";setText(intent.data?.getQueryParameter("invite").orEmpty())};root.addView(input)
        val personalInvite=input.text.toString().matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}"))
        if(personalInvite)input.visibility=android.view.View.GONE
        root.addView(TextView(this).apply{text=if(personalInvite)"Osebno povabilo je pripravljeno. Pritisnite POVEŽI; nastavitev ni treba vpisovati. / Особисте запрошення готове. Натисніть ПІДКЛЮЧИТИ." else "Odprite povezavo, ki ste jo prejeli od skrbnika. / Відкрийте посилання від опікуна."})
        val status=TextView(this);root.addView(status)
        root.addView(Button(this).apply{text="POVEŽI / ПІДКЛЮЧИТИ";setOnClickListener{
            val raw=input.text.toString().trim();val code=if(raw.contains('#'))raw.substringAfter('#') else raw
            if(!code.matches(Regex("[a-f0-9]{64}\\.[a-f0-9]{48}"))){status.text="Povabilo ni veljavno.";return@setOnClickListener}
            // Never replace an already configured patient backend from an external link.
            if(LiveBackend.url(this@CallPairActivity).isNotBlank()&&!com.rehab2.calls.CallNetwork.peer(this@CallPairActivity)){status.text="Ta naprava je že nastavljena kot pacientova. Povezavo odprite na telefonu.";return@setOnClickListener}
            isEnabled=false
            Thread {

                val result=runCatching {
                    val secret=com.rehab2.calls.CallPairPending.secret(this@CallPairActivity,code)
                    val token=code.substringBefore('.')+"."+secret
                    val response=runCatching{com.rehab2.calls.CallNetwork.pairRequest(token,"claim",JSONObject().put("invite",code).put("secret",secret))}
                        .getOrElse{com.rehab2.calls.CallNetwork.pairRequest(token,"status",JSONObject())}
                    LiveBackend.save(this@CallPairActivity,"https://novarehab-backend.onrender.com",token)
                    com.rehab2.calls.CallIdentity.remember(this@CallPairActivity,response)
                    getSharedPreferences("call_role",MODE_PRIVATE).edit().putBoolean("peer",true).putString("language",response.optString("language","sl")).commit();response
                }
                runOnUiThread{isEnabled=true;if(result.isSuccess){com.rehab2.calls.CallPairPending.clear(this@CallPairActivity);com.rehab2.calls.CallInstallHandoff.completed(this@CallPairActivity,code);status.text="Koda: "+result.getOrThrow().getString("confirmation");startActivity(Intent(this@CallPairActivity,CallPhoneActivity::class.java));finish()}else status.text="Povezava ni uspela ali je povabilo že uporabljeno. Zahtevajte novo povabilo."}
            }.start()
        }})
        if(personalInvite && b==null)root.getChildAt(root.childCount-1).post{root.getChildAt(root.childCount-1).performClick()}
    }
}
