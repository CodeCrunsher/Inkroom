package studio.paper.app

import android.graphics.*
import android.os.Looper
import android.view.View
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.*
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.io.*
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="w1280dp-h850dp-land-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SeedTest {
 private val vault get()=Vault(RuntimeEnvironment.getApplication())
 @Test fun bundle(){
  val v=vault
  val b=firstNote()
  v.save(b)
  val restored=v.load().first{it.id==b.id}
  assertEquals(b.pages.first().marks.size,restored.pages.first().marks.size)
  val out=ByteArrayOutputStream()
  v.backup(listOf(b),out)
  val clone=v.restore(out.toByteArray().inputStream()).single()
  assertNotEquals(b.id,clone.id)
  assertEquals(b.title,clone.title)
  assertEquals(b.pages.first().content,clone.pages.first().content)
 }
 @Test fun pdf(){
  val v=vault
  PDFBoxResourceLoader.init(v.context)
  val out=ByteArrayOutputStream()
  val p=Page(marks=listOf(Mark(Tool.Text,listOf(Dot(68f,99f)),text="Searchable note"),Mark(Tool.Line,listOf(Dot(200f,300f),Dot(500f,300f)))))
  exportPdf(v,listOf(p),out)
  val hash=v.ingest(out.toByteArray().inputStream())
  assertTrue(inspect(v,p.copy(pdf=hash)).body.contains("Searchable note"))
 }
 @Test fun eraser(){
  val marks=listOf(Mark(Tool.Line,listOf(Dot(10f,10f),Dot(90f,10f))))
  val trace=listOf(Dot(50f,10f))
  assertEquals(2,erase(marks,trace,6f,true).size)
  assertTrue(erase(marks,trace,6f,false).isEmpty())
 }
 @Test fun tablet(){
  val controller=Robolectric.buildActivity(MainActivity::class.java).setup()
  val root=controller.get().window.decorView
  repeat(22){
   Thread.sleep(40)
   Shadows.shadowOf(Looper.getMainLooper()).idleFor(40,TimeUnit.MILLISECONDS)
   root.measure(View.MeasureSpec.makeMeasureSpec(1280,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(850,View.MeasureSpec.EXACTLY))
   root.layout(0,0,1280,850)
  }
  val img=Bitmap.createBitmap(1280,850,Bitmap.Config.ARGB_8888)
  root.draw(Canvas(img))
  File("build/tablet.png").outputStream().use{img.compress(Bitmap.CompressFormat.PNG,100,it)}
  controller.pause().stop().destroy()
 }
}
