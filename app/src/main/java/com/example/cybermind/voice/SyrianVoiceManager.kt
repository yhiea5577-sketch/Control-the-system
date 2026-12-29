package com.example.cybermind.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class VoiceDiagnostics(
    val ttsInitialized: Boolean = false,
    val recognitionAvailable: Boolean = false,
    val selectedVoiceName: String = "غير محدد",
    val selectedLocaleTag: String = "—",
    val exactSyrianVoiceFound: Boolean = false,
    val availableArabicVoices: List<String> = emptyList(),
    val statusNoteAr: String = "بانتظار تهيئة محرك الصوت...",
    val isListening: Boolean = false,
    val isSpeaking: Boolean = false,
)

/**
 * Syrian Arabic (ar-SY) conversational speech & TTS manager.
 * Honestly checks actual installed voices on the device and selects ar-SY when present,
 * or the closest natural Arabic fallback (ar-LB / ar-JO / ar-EG / ar) without fabricating availability.
 * Guaranteed silent in Offline Silent Autonomous Mode.
 */
class SyrianVoiceManager(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var speechRecognizer: SpeechRecognizer? = null

    private val _state = MutableStateFlow(
        VoiceDiagnostics(
            recognitionAvailable = SpeechRecognizer.isRecognitionAvailable(context)
        )
    )
    val state: StateFlow<VoiceDiagnostics> = _state.asStateFlow()

    fun initTts() {
        if (tts != null) return
        runCatching {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    inspectAndSelectArabicVoice()
                } else {
                    _state.update {
                        it.copy(
                            ttsInitialized = false,
                            statusNoteAr = "تعذّر تهيئة محرك النطق TTS على هذا الجهاز."
                        )
                    }
                }
            }
        }
    }

    private fun inspectAndSelectArabicVoice() {
        val engine = tts ?: return
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        val arabicVoices = voices.filter { v -> v.locale.language.equals("ar", ignoreCase = true) }

        val priorityTags = listOf("ar-SY", "ar-LB", "ar-JO", "ar-PS", "ar-EG", "ar-SA", "ar")
        var chosen: Voice? = null
        for (tag in priorityTags) {
            chosen = arabicVoices.firstOrNull { v ->
                v.locale.toLanguageTag().equals(tag, ignoreCase = true) ||
                    (tag == "ar" && v.locale.language.equals("ar", true))
            }
            if (chosen != null) break
        }

        val syrianExact = chosen?.locale?.toLanguageTag()?.equals("ar-SY", true) == true
        if (chosen != null) {
            engine.voice = chosen
        } else {
            val syLocale = Locale.forLanguageTag("ar-SY")
            val avail = engine.isLanguageAvailable(syLocale)
            if (avail >= TextToSpeech.LANG_AVAILABLE) {
                engine.language = syLocale
            } else {
                engine.language = Locale.forLanguageTag("ar")
            }
        }

        engine.setPitch(1.0f)
        engine.setSpeechRate(1.02f)
        engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = true) }
            }

            override fun onDone(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false) }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _state.update { it.copy(isSpeaking = false) }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _state.update { it.copy(isSpeaking = false) }
            }
        })

        val note = when {
            syrianExact -> "تم العثور على صوت سوري أصلي (ar-SY) وتفعيله بنجاح."
            chosen != null -> "صوت ar-SY الأصلي غير مثبّت؛ تم اختيار أقرب بديل عربي متاح: ${chosen.locale.toLanguageTag()}"
            arabicVoices.isEmpty() -> "لا توجد حزمة صوت عربية مثبّتة حالياً في إعدادات TTS بالجهاز."
            else -> "تم تفعيل الصوت العربي الافتراضي."
        }

        _state.update {
            it.copy(
                ttsInitialized = true,
                selectedVoiceName = chosen?.name ?: engine.voice?.name ?: "الافتراضي",
                selectedLocaleTag = chosen?.locale?.toLanguageTag() ?: "ar (fallback)",
                exactSyrianVoiceFound = syrianExact,
                availableArabicVoices = arabicVoices.map { v -> "${v.locale.toLanguageTag()} · ${v.name}" },
                statusNoteAr = note
            )
        }
    }

    fun speakIfAllowed(text: String, isOfflineSilentMode: Boolean) {
        if (isOfflineSilentMode) return // Strictly silent in Offline Mode
        val engine = tts ?: return
        if (!_state.value.ttsInitialized) return
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cybermind_utt_${System.currentTimeMillis()}")
        _state.update { it.copy(isSpeaking = true) }
    }

    fun interruptSpeech() {
        runCatching { tts?.stop() }
        _state.update { it.copy(isSpeaking = false) }
    }

    fun startListening(
        preferOffline: Boolean = false,
        localeTag: String = "ar-SY",
        onResult: (String) -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("خدمة التعرّف الصوتي غير متاحة على هذا الجهاز أو المحاكي.")
            return
        }
        interruptSpeech()
        runCatching {
            speechRecognizer?.destroy()
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _state.update { it.copy(isListening = true) }
                    }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() {
                        _state.update { it.copy(isListening = false) }
                    }
                    override fun onError(error: Int) {
                        _state.update { it.copy(isListening = false) }
                        val hint = if (preferOffline) {
                            "تأكد من تنزيل حزمة $localeTag دون إنترنت في إعدادات النظام (رمز $error)."
                        } else {
                            "خطأ في الاستماع الصوتي (رمز $error). تأكد من صلاحية الميكروفون."
                        }
                        onError(hint)
                    }
                    override fun onResults(results: Bundle?) {
                        _state.update { it.copy(isListening = false) }
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull().orEmpty()
                        if (spoken.isNotBlank()) onResult(spoken)
                    }
                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                if (preferOffline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            speechRecognizer?.startListening(intent)
        }.onFailure { e ->
            _state.update { it.copy(isListening = false) }
            onError("تعذّر بدء الميكروفون: ${e.localizedMessage}")
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        _state.update { it.copy(isListening = false) }
    }

    fun release() {
        interruptSpeech()
        runCatching { speechRecognizer?.destroy() }
        runCatching { tts?.shutdown() }
        speechRecognizer = null
        tts = null
    }
}
