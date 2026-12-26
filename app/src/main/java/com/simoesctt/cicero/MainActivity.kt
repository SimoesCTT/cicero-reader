package com.simoesctt.cicero

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.view.Gravity
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Cicero — book reader narrator.
 * Import EPUB, PDF or text; Cicero reads it aloud on-device, chapter by
 * chapter, with play/pause, voices, speed and audio export. No account,
 * no cloud: your books stay on your phone.
 * Free: 20 minutes of narration a day. Pro US$9/month: unlimited,
 * chapter batch export. Unlock codes arrive by email after payment.
 */
class MainActivity : Activity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private var ttsReady = false
    private var book: Book? = null
    private var chapterIndex = 0
    private var chunkIndex = 0
    private var chunks: List<String> = emptyList()
    private var playing = false
    private var paused = false
    private var speed = 1.0f
    private var voices: List<Voice> = emptyList()
    private var exportQueue: MutableList<Int> = mutableListOf()
    private var exporting = false

    private lateinit var status: TextView
    private lateinit var bookTitle: TextView
    private lateinit var chapterLabel: TextView
    private lateinit var readerText: TextView
    private lateinit var playButton: Button
    private lateinit var chapterSpinner: Spinner
    private lateinit var voiceSpinner: Spinner
    private lateinit var ciceroVoiceSpinner: Spinner
    private lateinit var proLabel: TextView
    private val handler = Handler(Looper.getMainLooper())

    private val prefs get() = getSharedPreferences("cicero", MODE_PRIVATE)
    private fun todayYyyymm(): String =
        SimpleDateFormat("yyyyMM", Locale.US).format(Date())
    private fun todayKey(): String =
        SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
    private fun isPro(): Boolean =
        ProGate.isPro(prefs.getString("proUntil", null), todayYyyymm())
    private fun minutesUsedToday(): Int {
        if (prefs.getString("usageDay", "") != todayKey()) return 0
        return prefs.getInt("usageMinutes", 0)
    }
    private fun addUsageChars(chars: Int) {
        val mins = minutesUsedToday() + (chars / 900).coerceAtLeast(0)
        prefs.edit().putString("usageDay", todayKey())
            .putInt("usageMinutes", mins).apply()
        updateProLabel()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        buildUi()
        restoreLastBook()
        updateProLabel()
    }

    override fun onInit(statusCode: Int) {
        ttsReady = statusCode == TextToSpeech.SUCCESS
        if (ttsReady) {
            tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    handler.post { onUtteranceDone(utteranceId ?: "") }
                }
                @Deprecated("deprecated")
                override fun onError(utteranceId: String?) {
                    handler.post { setStatus("Narration error. Try another voice.") }
                }
            })
            loadVoices()
            setStatus("Cicero is ready. Import a book to begin.")
        } else {
            setStatus("No speech engine found on this phone. Install a text-to-speech engine, then reopen Cicero.")
        }
    }

    // ---------- UI ----------
    private fun gold(): Int = Color.parseColor("#C9A227")
    private fun label(text: String, size: Float = 15f, color: Int = Color.WHITE): TextView =
        TextView(this).apply {
            this.text = text; textSize = size; setTextColor(color)
            setPadding(0, 10, 0, 4)
        }
    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text; setTextColor(Color.BLACK)
            setBackgroundColor(gold()); setOnClickListener { action() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 6, 0, 6) }
        }

    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#111111"))
            setPadding(36, 36, 36, 36)
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.cicero_logo)
            layoutParams = LinearLayout.LayoutParams(220, 220).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        root.addView(logo)
        root.addView(label("CICERO", 30f, gold()).apply { gravity = Gravity.CENTER_HORIZONTAL })
        root.addView(label("The orator reads your books aloud.", 15f, Color.LTGRAY)
            .apply { gravity = Gravity.CENTER_HORIZONTAL })
        proLabel = label("", 14f, gold()); root.addView(proLabel)
        status = label("Starting Cicero…", 14f, Color.LTGRAY); root.addView(status)

        root.addView(button("Import book (EPUB, PDF or text)") { pickBook() })
        bookTitle = label("No book loaded", 18f); root.addView(bookTitle)
        chapterLabel = label("", 14f, Color.LTGRAY); root.addView(chapterLabel)
        chapterSpinner = Spinner(this); root.addView(chapterSpinner)
        root.addView(button("Open selected chapter") { openChapter(chapterSpinner.selectedItemPosition) })

        playButton = button("▶  Play") { togglePlay() }; root.addView(playButton)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val prev = button("⏮ Chapter") { openChapter(chapterIndex - 1) }
        val next = button("Chapter ⏭") { openChapter(chapterIndex + 1) }
        prev.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        next.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        row.addView(prev); row.addView(next); root.addView(row)
        root.addView(button("■  Stop") { stopNarration() })

        root.addView(label("Narrator voice (default: The Orator)"))
        ciceroVoiceSpinner = Spinner(this); root.addView(ciceroVoiceSpinner)
        ciceroVoiceSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Voices.pickerLabels
        )
        val savedVoice = prefs.getInt("ciceroVoiceIndex", 0)
        ciceroVoiceSpinner.setSelection(savedVoice.coerceIn(0, Voices.pickerLabels.size - 1))
        root.addView(button("Use narrator voice") { applyCiceroVoice() })
        root.addView(button("▶  Preview voice") { previewVoice() })
        root.addView(label("Phone voice (system)"))
        voiceSpinner = Spinner(this); root.addView(voiceSpinner)
        root.addView(button("Use selected phone voice") { applyVoice() })

        root.addView(label("Speed"))
        val speedBar = SeekBar(this).apply { max = 20; progress = 10 }
        speedBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar?, value: Int, fromUser: Boolean) {
                speed = 0.5f + value * 0.05f
                if (ttsReady) tts.setSpeechRate(speed)
                setStatus("Speed ${String.format(Locale.US, "%.2f", speed)}×")
            }
            override fun onStartTrackingTouch(bar: SeekBar?) {}
            override fun onStopTrackingTouch(bar: SeekBar?) {}
        })
        root.addView(speedBar)

        root.addView(button("Export chapter audio (Pro)") { exportChapters(listOf(chapterIndex)) })
        root.addView(button("Export whole book, chapter by chapter (Pro)") {
            val b = book ?: run { toast("Import a book first."); return@button }
            exportChapters(b.chapters.indices.toList())
        })
        root.addView(button("Cicero Pro — US$9/month") { showPro() })
        root.addView(button("Enter unlock code") { showUnlock() })

        root.addView(label("Now reading"))
        readerText = label("", 16f).apply { setLineSpacing(4f, 1.15f) }
        root.addView(readerText)
        root.addView(label(
            "Your books never leave this phone. Cicero narrates on-device. " +
                "Support: ${ProGate.SUPPORT_EMAIL}", 13f, Color.GRAY
        ))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun setStatus(s: String) { status.text = s }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun updateProLabel() {
        proLabel.text = if (isPro()) {
            "Cicero Pro active until end of ${prefs.getString("proUntil", "")} — unlimited narration."
        } else {
            "Free: ${minutesUsedToday()}/${ProGate.FREE_MINUTES_PER_DAY} minutes used today. " +
                "Pro US$9/month: unlimited + audio export."
        }
    }

    // ---------- Import ----------
    private fun pickBook() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf(
                "application/epub+zip", "application/pdf", "text/plain",
                "application/octet-stream"
            ))
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, 41)
    }

    @Deprecated("deprecated")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 41 || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        Thread {
            try {
                val name = queryName(uri)
                val bytes = contentResolver.openInputStream(uri)?.readBytes()
                    ?: throw IllegalArgumentException("Could not read that file.")
                val parsed = BookParser.parse(name, bytes)
                // Persist for next launch
                val dir = File(filesDir, "books").apply { mkdirs() }
                File(dir, "last.bin").writeBytes(bytes)
                prefs.edit().putString("lastName", name).apply()
                handler.post { loadBook(parsed, 0) }
            } catch (e: Exception) {
                handler.post { toast(e.message ?: "Could not import that book.") }
            }
        }.start()
    }

    private fun queryName(uri: Uri): String {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) return c.getString(i) ?: "book.epub"
        }
        return uri.lastPathSegment ?: "book.epub"
    }

    private fun restoreLastBook() {
        val name = prefs.getString("lastName", null) ?: return
        val file = File(File(filesDir, "books"), "last.bin")
        if (!file.exists()) return
        Thread {
            try {
                val parsed = BookParser.parse(name, file.readBytes())
                val ch = prefs.getInt("lastChapter", 0)
                handler.post { loadBook(parsed, ch) }
            } catch (_: Exception) { }
        }.start()
    }

    private fun loadBook(b: Book, chapter: Int) {
        book = b
        bookTitle.text = b.title
        chapterSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item,
            b.chapters.mapIndexed { i, c -> "${i + 1}. ${c.title}" }
        )
        val rustMins = RustCore.minutesOr(b.chapters.joinToString(" ") { it.text }, b.approxMinutes)
        setStatus("${b.chapters.size} chapters, about $rustMins minutes of narration." +
            if (RustCore.available) " Rust core active." else "")
        openChapter(chapter.coerceIn(0, b.chapters.size - 1))
    }

    private fun openChapter(index: Int) {
        val b = book ?: run { toast("Import a book first."); return }
        if (index !in b.chapters.indices) { toast("No more chapters."); return }
        stopNarration()
        chapterIndex = index
        chunkIndex = 0
        val ch = b.chapters[index]
        chunks = BookParser.chunks(ch.text)
        chapterSpinner.setSelection(index)
        chapterLabel.text = "Chapter ${index + 1} of ${b.chapters.size}: ${ch.title} " +
            "(about ${(ch.text.length / 900).coerceAtLeast(1)} min)"
        readerText.text = ch.text.take(4000)
        prefs.edit().putInt("lastChapter", index).apply()
    }

    // ---------- Narration ----------
    private fun togglePlay() {
        if (!ttsReady) { toast("Speech engine not ready yet."); return }
        if (book == null) { toast("Import a book first."); return }
        if (playing && !paused) {
            // Pause: stop current utterance, resume restarts this chunk.
            tts.stop(); paused = true; playing = false
            playButton.text = "▶  Resume"
            setStatus("Paused.")
            return
        }
        val block = ProGate.blockReason(minutesUsedToday(), isPro())
        if (block != null) { showPro(block); return }
        paused = false; playing = true
        playButton.text = "⏸  Pause"
        speakCurrent()
    }

    private fun speakCurrent() {
        if (chunkIndex >= chunks.size) {
            // Next chapter automatically
            val b = book ?: return
            if (chapterIndex + 1 < b.chapters.size) {
                openChapter(chapterIndex + 1)
                playing = true; playButton.text = "⏸  Pause"
                speakCurrent()
            } else {
                stopNarration(); setStatus("Finished. Cicero rests.")
            }
            return
        }
        val text = chunks[chunkIndex]
        readerText.text = text
        tts.setSpeechRate(speed)
        val params = Bundle()
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "cicero-$chapterIndex-$chunkIndex")
        setStatus("Reading chapter ${chapterIndex + 1}, part ${chunkIndex + 1} of ${chunks.size}.")
    }

    private fun onUtteranceDone(id: String) {
        if (exporting) { continueExport(); return }
        if (!playing) return
        if (chunkIndex < chunks.size) addUsageChars(chunks[chunkIndex].length)
        val block = ProGate.blockReason(minutesUsedToday(), isPro())
        if (block != null) {
            stopNarration(); showPro(block); return
        }
        chunkIndex++
        speakCurrent()
    }

    private fun stopNarration() {
        if (ttsReady) tts.stop()
        playing = false; paused = false; exporting = false
        if (::playButton.isInitialized) playButton.text = "▶  Play"
    }

    private fun loadVoices() {
        try {
            voices = tts.voices?.filter { !it.isNetworkConnectionRequired }
                ?.sortedBy { it.name } ?: emptyList()
            if (voices.isEmpty()) voices = tts.voices?.sortedBy { it.name } ?: emptyList()
            voiceSpinner.adapter = ArrayAdapter(
                this, android.R.layout.simple_spinner_dropdown_item,
                voices.map { "${it.name} (${it.locale.displayLanguage})" }
                    .ifEmpty { listOf("Default voice") }
            )
        } catch (_: Exception) { }
    }

    private fun applyCiceroVoice() {
        val i = ciceroVoiceSpinner.selectedItemPosition
        prefs.edit().putInt("ciceroVoiceIndex", i).apply()
        val id = Voices.idAt(i)
        if (id == Voices.DEFAULT_ID) {
            speed = Voices.ORATOR_SPEED
            if (ttsReady) { tts.setSpeechRate(speed); tts.setPitch(Voices.ORATOR_PITCH) }
            toast("The Orator: deep epic narrator, default voice.")
            setStatus("Narrator: The Orator (deep epic preset, default).")
        } else {
            if (ttsReady) tts.setPitch(1.0f)
            toast("Narrator voice: ${Voices.pickerLabels[i]}")
            setStatus("Narrator: ${Voices.pickerLabels[i]}. Samples: simoesctt.github.io/cicero-model")
        }
    }

    private fun previewVoice() {
        if (!ttsReady) { toast("Speech engine not ready yet."); return }
        applyCiceroVoice()
        tts.speak(Voices.SAMPLE_LINE, TextToSpeech.QUEUE_FLUSH, Bundle(), "cicero-preview")
    }

    private fun applyVoice() {
        val i = voiceSpinner.selectedItemPosition
        if (i in voices.indices) {
            tts.voice = voices[i]
            toast("Voice: ${voices[i].name}")
        }
    }

    // ---------- Export (Pro) ----------
    private fun exportChapters(indices: List<Int>) {
        val b = book ?: run { toast("Import a book first."); return }
        if (!ttsReady) { toast("Speech engine not ready yet."); return }
        if (!isPro()) {
            showPro("Audio export is a Cicero Pro feature. Pro is US$9/month: " +
                "unlimited narration and chapter-by-chapter audio files for your audiobook shelf.")
            return
        }
        stopNarration()
        exportQueue = indices.toMutableList()
        exporting = true
        setStatus("Exporting audio… keep Cicero open.")
        continueExport()
    }

    private fun continueExport() {
        val b = book ?: run { exporting = false; return }
        if (exportQueue.isEmpty()) {
            exporting = false
            val dir = File(getExternalFilesDir(null), "CiceroAudio")
            setStatus("Export complete. Audio files are in ${dir.absolutePath}")
            toast("Export complete: ${dir.absolutePath}")
            return
        }
        val idx = exportQueue.removeAt(0)
        val ch = b.chapters[idx]
        val dir = File(getExternalFilesDir(null), "CiceroAudio").apply { mkdirs() }
        val safe = b.title.replace(Regex("[^A-Za-z0-9 ]"), "").trim().replace(' ', '-')
        val file = File(dir, "$safe-chapter-${idx + 1}.wav")
        val parts = BookParser.chunks(ch.text)
        // synthesizeToFile overwrites per call, so export chapter text in one
        // utterance where the engine allows; long chapters are split by the
        // engine queue into the same file sequentially via part files.
        if (parts.size == 1) {
            tts.synthesizeToFile(parts[0], Bundle(), file, "export-$idx")
        } else {
            // Write a playlist of part files, then note it in status.
            parts.forEachIndexed { p, text ->
                val pf = File(dir, "$safe-chapter-${idx + 1}-part-${p + 1}.wav")
                tts.synthesizeToFile(text, Bundle(), pf, "export-$idx-$p")
            }
            // Last utterance triggers continueExport via onDone.
        }
        setStatus("Exporting chapter ${idx + 1} of ${b.chapters.size}…")
    }

    // ---------- Pro ----------
    private fun showPro(message: String? = null) {
        val text = message ?: (
            "Cicero Pro — US$9/month.\n\n" +
                "Free: ${ProGate.FREE_MINUTES_PER_DAY} minutes of narration a day.\n" +
                "Pro: unlimited narration, whole-book chapter batch, audio export.\n\n" +
                "Subscribe and your monthly unlock code arrives by email. " +
                "Enter it in Cicero; no account, works offline."
            )
        val builder = AlertDialog.Builder(this)
            .setTitle("Cicero Pro")
            .setMessage(text)
            .setNegativeButton("Later", null)
        if (ProGate.STRIPE_PRO_URL.isNotEmpty()) {
            builder.setPositiveButton("Subscribe US$9/month") { _, _ ->
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ProGate.STRIPE_PRO_URL)))
            }
        } else {
            builder.setPositiveButton("Email to subscribe") { _, _ ->
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = Uri.parse("mailto:${ProGate.SUPPORT_EMAIL}")
                    putExtra(Intent.EXTRA_SUBJECT, "Cicero Pro subscription")
                    putExtra(Intent.EXTRA_TEXT, "I want Cicero Pro (US$9/month). Please send payment details and my unlock code.")
                }
                startActivity(intent)
            }
        }
        builder.setNeutralButton("Enter code") { _, _ -> showUnlock() }
        builder.show()
    }

    private fun showUnlock() {
        val input = EditText(this).apply { hint = "CCyyyymm-XXXX-XXXX-XXXX" }
        AlertDialog.Builder(this)
            .setTitle("Enter unlock code")
            .setView(input)
            .setPositiveButton("Unlock") { _, _ ->
                val until = ProGate.unlockUntil(input.text.toString().trim(), todayYyyymm())
                if (until != null) {
                    prefs.edit().putString("proUntil", until).apply()
                    updateProLabel()
                    toast("Cicero Pro unlocked until end of $until.")
                } else {
                    toast("That code is not valid for this month.")
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
