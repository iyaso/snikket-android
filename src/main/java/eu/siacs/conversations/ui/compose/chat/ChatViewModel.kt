package eu.siacs.conversations.ui.compose.chat

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.siacs.conversations.Config
import eu.siacs.conversations.data.ChatListItemUi
import eu.siacs.conversations.data.MessageUi
import eu.siacs.conversations.data.SnikketRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream

@Immutable
data class ChatScreenUiState(
    val conversationUuid: String = "",
    val chat: ChatListItemUi? = null,
    val messages: List<MessageUi> = emptyList(),
    val composerText: String = "",
    val replyingTo: MessageUi? = null,
    val editingMessage: MessageUi? = null,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Int = 0,
    val playingAudioUuid: String? = null,
    val playingAudioPositionMs: Long = 0L,
    val playingAudioDurationMs: Long = 0L,
    val audioPlaybackError: String? = null,
)

class ChatViewModel(private val conversationUuid: String) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatScreenUiState(conversationUuid = conversationUuid))
    val uiState: StateFlow<ChatScreenUiState> = _uiState.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingTimerJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var playbackProgressJob: Job? = null
    private var pendingPlayAudioUuid: String? = null

    init {
        viewModelScope.launch {
            SnikketRepository.prepareSilentOmemoSession(conversationUuid)
        }
        viewModelScope.launch {
            combine(
                SnikketRepository.observeConversation(conversationUuid),
                SnikketRepository.observeMessages(conversationUuid),
            ) { chat, messages -> chat to messages }.collect { (chat, messages) ->
                _uiState.update {
                    it.copy(
                        chat = chat,
                        messages = messages,
                    )
                }
                if (chat != null && chat.unreadCount > 0) {
                    SnikketRepository.markRead(conversationUuid)
                }
                val pendingUuid = pendingPlayAudioUuid
                if (pendingUuid != null) {
                    val readyMsg = messages.firstOrNull { it.uuid == pendingUuid && it.filePath != null }
                    if (readyMsg != null) {
                        pendingPlayAudioUuid = null
                        startAudioPlayback(readyMsg)
                    }
                }
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        _uiState.update { it.copy(composerText = text) }
    }

    fun startReply(message: MessageUi) {
        _uiState.update { it.copy(replyingTo = message, editingMessage = null) }
    }

    fun startEdit(message: MessageUi) {
        _uiState.update {
            it.copy(
                editingMessage = message,
                replyingTo = null,
                composerText = message.body,
            )
        }
    }

    fun clearReplyOrEdit() {
        _uiState.update { state ->
            val resetText = if (state.editingMessage != null) "" else state.composerText
            state.copy(replyingTo = null, editingMessage = null, composerText = resetText)
        }
    }

    fun sendTextMessage() {
        val state = _uiState.value
        val body = state.composerText.trim()
        if (body.isEmpty()) return
        val replyTo = state.replyingTo
        val editingUuid = state.editingMessage?.uuid
        _uiState.update {
            it.copy(
                composerText = "",
                replyingTo = null,
                editingMessage = null,
            )
        }
        viewModelScope.launch {
            SnikketRepository.sendMessageSuspend(
                conversationUuid = conversationUuid,
                body = body,
                replyTo = replyTo,
                editingMessageUuid = editingUuid,
            )
        }
    }

    fun retryMessage(messageUuid: String) {
        viewModelScope.launch {
            SnikketRepository.retryFailedMessage(conversationUuid, messageUuid)
        }
    }

    fun toggleReaction(messageUuid: String, emoji: String) {
        SnikketRepository.toggleReaction(conversationUuid, messageUuid, emoji)
    }

    fun attachImage(uri: Uri) {
        SnikketRepository.attachImage(conversationUuid, uri)
    }

    fun attachFile(uri: Uri) {
        SnikketRepository.attachFile(conversationUuid, uri)
    }

    fun toggleMute() {
        SnikketRepository.toggleMute(conversationUuid)
    }

    fun togglePin() {
        SnikketRepository.togglePin(conversationUuid)
    }

    fun clearHistory() {
        SnikketRepository.clearHistory(conversationUuid)
    }

    fun archiveChat() {
        SnikketRepository.archiveConversation(conversationUuid)
    }

    fun startCall(video: Boolean): Boolean {
        return SnikketRepository.startCall(conversationUuid, video)
    }

    fun startVoiceRecording(context: Context) {
        if (_uiState.value.isRecordingVoice) return
        val outputFile = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        try {
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            recordingFile = outputFile
            _uiState.update { it.copy(isRecordingVoice = true, recordingSeconds = 0) }
            recordingTimerJob?.cancel()
            recordingTimerJob = viewModelScope.launch {
                while (true) {
                    delay(1_000L)
                    _uiState.update { it.copy(recordingSeconds = it.recordingSeconds + 1) }
                }
            }
        } catch (e: Exception) {
            Log.e(Config.LOGTAG, "Failed to start voice recording", e)
            recorder.release()
            outputFile.delete()
        }
    }

    fun stopAndSendVoiceRecording() {
        if (!_uiState.value.isRecordingVoice) return
        recordingTimerJob?.cancel()
        val file = recordingFile
        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Voice recorder stop failed", e)
        } finally {
            mediaRecorder?.release()
            mediaRecorder = null
            recordingFile = null
            _uiState.update { it.copy(isRecordingVoice = false, recordingSeconds = 0) }
        }
        if (file != null && file.exists() && file.length() > 512L) {
            SnikketRepository.attachFile(conversationUuid, Uri.fromFile(file))
        }
    }

    fun cancelVoiceRecording() {
        recordingTimerJob?.cancel()
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        } finally {
            mediaRecorder?.release()
            mediaRecorder = null
            recordingFile?.delete()
            recordingFile = null
            _uiState.update { it.copy(isRecordingVoice = false, recordingSeconds = 0) }
        }
    }

    fun toggleAudioPlayback(message: MessageUi) {
        if (_uiState.value.playingAudioUuid == message.uuid) {
            stopAudioPlayback()
            return
        }
        val path = message.filePath
        if (path == null) {
            if (message.isDownloading) {
                pendingPlayAudioUuid = message.uuid
                return
            }
            if (message.canDownload) {
                pendingPlayAudioUuid = message.uuid
                val started = SnikketRepository.downloadFile(conversationUuid, message.uuid)
                if (!started) {
                    pendingPlayAudioUuid = null
                    _uiState.update { it.copy(audioPlaybackError = "Unable to download voice message") }
                }
            } else {
                _uiState.update { it.copy(audioPlaybackError = "Voice message file is unavailable") }
            }
            return
        }
        pendingPlayAudioUuid = null
        startAudioPlayback(message)
    }

    fun clearAudioPlaybackError() {
        _uiState.update { it.copy(audioPlaybackError = null) }
    }

    private fun startAudioPlayback(message: MessageUi) {
        val path = message.filePath ?: return
        val file = File(path)
        if (!file.exists() || !file.canRead()) {
            if (message.canDownload) {
                pendingPlayAudioUuid = message.uuid
                SnikketRepository.downloadFile(conversationUuid, message.uuid)
            } else {
                _uiState.update { it.copy(audioPlaybackError = "Voice message file is unavailable") }
            }
            return
        }
        stopAudioPlayback()
        val player = MediaPlayer()
        mediaPlayer = player
        _uiState.update {
            it.copy(
                playingAudioUuid = message.uuid,
                playingAudioPositionMs = 0L,
                playingAudioDurationMs = message.audioDurationMs,
                audioPlaybackError = null,
            )
        }
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            try {
                FileInputStream(file).use { fis ->
                    player.setDataSource(fis.fd)
                }
            } catch (_: Exception) {
                player.setDataSource(path)
            }
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer !== prepared) {
                    runCatching { prepared.release() }
                    return@setOnPreparedListener
                }
                val actualDurationMs = prepared.duration.toLong().takeIf { it > 0L }
                    ?: message.audioDurationMs
                _uiState.update {
                    it.copy(
                        playingAudioUuid = message.uuid,
                        playingAudioPositionMs = 0L,
                        playingAudioDurationMs = actualDurationMs,
                    )
                }
                try {
                    prepared.start()
                    playbackProgressJob?.cancel()
                    playbackProgressJob = viewModelScope.launch {
                        while (mediaPlayer === prepared) {
                            val playing = runCatching { prepared.isPlaying }.getOrDefault(false)
                            if (!playing) break
                            val pos = runCatching { prepared.currentPosition.toLong() }.getOrDefault(0L)
                            _uiState.update { state ->
                                if (state.playingAudioUuid == message.uuid) {
                                    state.copy(playingAudioPositionMs = pos.coerceAtLeast(0L))
                                } else {
                                    state
                                }
                            }
                            delay(150L)
                        }
                    }
                } catch (e: Exception) {
                    Log.w(Config.LOGTAG, "Could not start audio playback", e)
                    stopAudioPlayback("Could not play voice message")
                }
            }
            player.setOnCompletionListener { completed ->
                if (mediaPlayer === completed) {
                    stopAudioPlayback()
                }
            }
            player.setOnErrorListener { failed, what, extra ->
                Log.w(Config.LOGTAG, "MediaPlayer error (what=$what, extra=$extra) for $path")
                if (mediaPlayer === failed) {
                    stopAudioPlayback("Could not play voice message")
                }
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Could not play audio message: $path", e)
            stopAudioPlayback("Could not play voice message")
        }
    }

    private fun stopAudioPlayback(errorMessage: String? = null) {
        playbackProgressJob?.cancel()
        playbackProgressJob = null
        val player = mediaPlayer
        mediaPlayer = null
        if (player != null) {
            runCatching {
                if (player.isPlaying) {
                    player.stop()
                }
            }
            runCatching { player.release() }
        }
        _uiState.update {
            it.copy(
                playingAudioUuid = null,
                playingAudioPositionMs = 0L,
                playingAudioDurationMs = 0L,
                audioPlaybackError = errorMessage ?: it.audioPlaybackError,
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        cancelVoiceRecording()
        stopAudioPlayback()
    }
}
