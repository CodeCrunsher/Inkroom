package studio.paper.app

import android.app.*
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import java.io.File

class AudioCapture : Service() {
    companion object {
        @Volatile var owner = ""

        @Volatile var started = 0L

        @Volatile var message = ""
    }
    private var recorder: MediaRecorder? = null
    private var output: File? = null
    override fun onBind(intent: Intent?) = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "stop") {
            stopSelf()
            return START_NOT_STICKY
        }
        if (recorder != null)return START_NOT_STICKY
        val id = intent?.getStringExtra("note") ?: return START_NOT_STICKY
        val channel = "notes_audio"
        val notif = if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(channel, "Audio notes", NotificationManager.IMPORTANCE_LOW))
            Notification.Builder(this, channel)
        } else {
            Notification.Builder(this)
        }
        val action = PendingIntent.getService(this, 2, Intent(this, AudioCapture::class.java).setAction("stop"), PendingIntent.FLAG_IMMUTABLE)
        try {
            startForeground(51, notif.setSmallIcon(android.R.drawable.ic_btn_speak_now).setContentTitle("Recording audio note").setOngoing(true).addAction(android.R.drawable.ic_media_pause, "Stop", action).build())
            val folder = File(filesDir, "clips").apply { mkdirs() }
            val time = now()
            val file = File(folder, "$id.$time.tmp")
            output = file
            recorder = if (Build.VERSION.SDK_INT >= 31)MediaRecorder(this)else MediaRecorder()
            recorder!!.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(file.path)
                prepare()
                start()
            }
            started = time
            owner = id
        } catch (e: Exception) {
            message = "Could not record audio"
            stopSelf()
        }
        return START_NOT_STICKY
    }
    override fun onDestroy() {
        try {
            recorder?.stop()
            output?.let { if (it.length() > 0)check(it.renameTo(File(it.parentFile, it.nameWithoutExtension + ".m4a"))) }
        } catch (e: Exception) {
            message = "Recording too short or interrupted"
        } finally {
            recorder?.release()
            owner = ""
            started = 0
            super.onDestroy()
        }
    }
}
