package com.rehab2.workspace

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.view.WindowManager
import android.widget.ImageView
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.rehab2.settings.L10n

internal object InvitationQr {
    fun link(origin:String,code:String):String=InvitationFormat.link(origin,code)
    fun deviceCode(raw:String,origin:String):String?=InvitationFormat.device(raw,origin)
    fun show(host:Activity,value:String):AlertDialog {
        val grid=QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,640,640)
        val pixels=IntArray(640*640){if(grid[it%640,it/640])android.graphics.Color.BLACK else android.graphics.Color.WHITE}
        val image=ImageView(host).apply{
            adjustViewBounds=true
            setImageBitmap(Bitmap.createBitmap(pixels,640,640,Bitmap.Config.ARGB_8888))
            contentDescription=L10n.uiText(host,"workspace.qr")
        }
        return AlertDialog.Builder(host).setTitle(L10n.uiText(host,"workspace.qr"))
            .setView(image).setNegativeButton(android.R.string.cancel,null).create().apply{
                window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                setOnDismissListener{image.setImageDrawable(null)}
                show()
            }
    }
}
