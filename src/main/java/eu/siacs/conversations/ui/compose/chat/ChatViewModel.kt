package eu.siacs.conversations.ui.compose.chat

import android.content.Context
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
)

class ChatViewModel(private val conversationUuid: String) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatScreenUiState(conversationUuid = conversationUuid))
    val uiState: StateFlow<ChatScreenUiState> = _uiState.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var recordingFile: File? = null
    private var recordingTimerJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null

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
        val path = message.filePath ?: return
        if (_uiState.value.playingAudioUuid == message.uuid) {
            stopAudioPlayback()
            return
        }
        stopAudioPlayback()
        try {
            val player = MediaPlayer().apply {
                setDataSource(path)
                prepare()
                setOnCompletionListener {
                    stopAudioPlayback()
                }
                start()
            }
            mediaPlayer = player
            _uiState.update { it.copy(playingAudioUuid = message.uuid) }
        } catch (e: Exception) {
            Log.w(Config.LOGTAG, "Could not play audio message", e)
            stopAudioPlayback()
        }
    }

    private fun stopAudioPlayback() {
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null
        _uiState.update { it.copy(playingAudioUuid = null) }
    }

    override fun onCleared() {
        super.onCleared()
        cancelVoiceRecording()
        stopAudioPlayback()
    }
}
