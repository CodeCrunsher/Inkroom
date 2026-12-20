package studio.paper.app

import android.app.Activity
import android.graphics.Bitmap
import android.content.Intent
import android.content.IntentSender
import android.net.Uri

object Extra{
 const val enabled=false
 suspend fun scan(a:Activity):IntentSender=error("Requires Lab")
 fun result(data:Intent):Uri?=null
 suspend fun read(img:Bitmap):String=error("Requires Lab")
 suspend fun translate(text:String,code:String):String=error("Requires Lab")
 suspend fun nano(text:String):String=error("Requires Lab")
}
