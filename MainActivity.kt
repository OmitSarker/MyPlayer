package com.example.myplayer

import android.Manifest
import android.content.ContentUris
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

@OptIn(UnstableApi::class)
class MainActivity : AppCompatActivity() {
    private lateinit var player: ExoPlayer
    private lateinit var list: ListView
    private var equalizer: Equalizer? = null
    private var preset = 0

    private val askPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) loadSongs() else toast("গান দেখতে অনুমতি দিন")
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        player = ExoPlayer.Builder(this).build()
        val audio = getSystemService(AUDIO_SERVICE) as AudioManager
        val session = audio.generateAudioSessionId()
        player.audioSessionId = session
        equalizer = runCatching { Equalizer(0, session).apply { enabled = true } }.getOrNull()

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val banner = ImageView(this).apply {
            setImageResource(R.drawable.art)
            adjustViewBounds = true
        }
        root.addView(banner, LinearLayout.LayoutParams(-1, -2))
        list = ListView(this)
        root.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))

        val bar = LinearLayout(this)
        fun button(label: String, action: () -> Unit) {
            val b = Button(this).apply {
                text = label
                setOnClickListener { action() }
            }
            bar.addView(b, LinearLayout.LayoutParams(0, -2, 1f))
        }
        button("আগের") { player.seekToPreviousMediaItem() }
        button("প্লে/পজ") { if (player.isPlaying) player.pause() else player.play() }
        button("পরের") { player.seekToNextMediaItem() }
        button("EQ") { nextPreset() }
        root.addView(bar)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val s = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(s.left, s.top, s.right, s.bottom)
            insets
        }

        val permission =
            if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
            else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadSongs()
        } else {
            askPermission.launch(permission)
        }
    }

    private fun loadSongs() {
        val titles = mutableListOf<String>()
        val items = mutableListOf<MediaItem>()
        val uri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        contentResolver.query(
            uri,
            arrayOf(MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE),
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            MediaStore.Audio.Media.TITLE
        )?.use { c ->
            while (c.moveToNext()) {
                titles.add(c.getString(1) ?: "নামহীন")
                items.add(MediaItem.fromUri(ContentUris.withAppendedId(uri, c.getLong(0))))
            }
        }
        list.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, titles)
        list.setOnItemClickListener { _, _, position, _ ->
            player.setMediaItems(items, position, 0L)
            player.prepare()
            player.play()
        }
        if (items.isEmpty()) toast("কোনো গান পাওয়া যায়নি")
    }

    private fun nextPreset() {
        val eq = equalizer ?: return toast("ইকুয়ালাইজার পাওয়া যায়নি")
        val count = eq.numberOfPresets.toInt()
        if (count == 0) return toast("কোনো প্রিসেট নেই")
        preset = (preset + 1) % count
        eq.usePreset(preset.toShort())
        toast(eq.getPresetName(preset.toShort()))
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    override fun onDestroy() {
        equalizer?.release()
        player.release()
        super.onDestroy()
    }
}
