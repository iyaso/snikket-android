package eu.siacs.conversations.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Bitmap
import android.os.IBinder
import android.util.Log
import eu.siacs.conversations.Config
import eu.siacs.conversations.entities.Account
import eu.siacs.conversations.services.XmppConnectionService
import eu.siacs.conversations.xmpp.OnKeyStatusUpdated
import eu.siacs.conversations.xmpp.OnUpdateBlocklist
import eu.siacs.conversations.crypto.axolotl.AxolotlService
import im.conversations.android.xmpp.model.data.Data
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.atomic.AtomicInteger

data class CaptchaChallenge(
    val accountJid: String,
    val data: Data,
    val bitmap: Bitmap,
)

/**
 * Lifecycle-aware singleton bridge that binds to [XmppConnectionService] and exposes
 * reactive Flows for all Jetpack Compose ViewModels.
 */
object XmppServiceConnector :
    XmppConnectionService.OnConversationUpdate,
    XmppConnectionService.OnAccountUpdate,
    XmppConnectionService.OnRosterUpdate,
    XmppConnectionService.OnMucRosterUpdate,
    XmppConnectionService.OnCaptchaRequested,
    XmppConnectionService.OnShowErrorToast,
    OnUpdateBlocklist,
    OnKeyStatusUpdated {

    private val bindCount = AtomicInteger(0)

    private val _service = MutableStateFlow<XmppConnectionService?>(null)
    val service: StateFlow<XmppConnectionService?> = _service.asStateFlow()

    private val _conversationTick = MutableStateFlow(0L)
    val conversationTick: StateFlow<Long> = _conversationTick.asStateFlow()

    private val _accountTick = MutableStateFlow(0L)
    val accountTick: StateFlow<Long> = _accountTick.asStateFlow()

    private val _rosterTick = MutableStateFlow(0L)
    val rosterTick: StateFlow<Long> = _rosterTick.asStateFlow()

    private val _captchaChallenge = MutableSharedFlow<CaptchaChallenge>(extraBufferCapacity = 4)
    val captchaChallenge: SharedFlow<CaptchaChallenge> = _captchaChallenge.asSharedFlow()

    private val _errorToastRes = MutableSharedFlow<Int>(extraBufferCapacity = 8)
    val errorToastRes: SharedFlow<Int> = _errorToastRes.asSharedFlow()

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName, binder: IBinder) {
            val xmppBinder = binder as? XmppConnectionService.XmppConnectionBinder ?: return
            val svc = xmppBinder.service
            registerListeners(svc)
            _service.value = svc
            bumpAllTicks()
        }

        override fun onServiceDisconnected(name: ComponentName) {
            _service.value = null
        }
    }

    fun bind(context: Context) {
        val appContext = context.applicationContext
        if (bindCount.getAndIncrement() == 0) {
            val intent = Intent(appContext, XmppConnectionService::class.java).apply {
                action = "ui"
            }
            try {
                appContext.startService(intent)
            } catch (e: IllegalStateException) {
                Log.w(Config.LOGTAG, "Unable to start XmppConnectionService from Compose UI", e)
            }
            appContext.bindService(intent, connection, Context.BIND_AUTO_CREATE)
        } else {
            _service.value?.let {
                registerListeners(it)
                bumpAllTicks()
            }
        }
    }

    fun unbind(context: Context) {
        val appContext = context.applicationContext
        if (bindCount.decrementAndGet() <= 0) {
            bindCount.set(0)
            _service.value?.let { unregisterListeners(it) }
            try {
                appContext.unbindService(connection)
            } catch (e: IllegalArgumentException) {
                Log.w(Config.LOGTAG, "Service already unbound", e)
            }
            _service.value = null
        }
    }

    fun notifyLocalChange() {
        bumpAllTicks()
    }

    private fun bumpAllTicks() {
        _conversationTick.update { it + 1 }
        _accountTick.update { it + 1 }
        _rosterTick.update { it + 1 }
    }

    private fun registerListeners(svc: XmppConnectionService) {
        svc.setOnConversationListChangedListener(this)
        svc.setOnAccountListChangedListener(this)
        svc.setOnRosterUpdateListener(this)
        svc.setOnMucRosterUpdateListener(this)
        svc.setOnCaptchaRequestedListener(this)
        svc.setOnShowErrorToastListener(this)
        svc.setOnUpdateBlocklistListener(this)
        svc.setOnKeyStatusUpdatedListener(this)
    }

    private fun unregisterListeners(svc: XmppConnectionService) {
        svc.removeOnConversationListChangedListener(this)
        svc.removeOnAccountListChangedListener(this)
        svc.removeOnRosterUpdateListener(this)
        svc.removeOnMucRosterUpdateListener(this)
        svc.removeOnCaptchaRequestedListener(this)
        svc.removeOnShowErrorToastListener(this)
        svc.removeOnUpdateBlocklistListener(this)
        svc.removeOnNewKeysAvailableListener(this)
    }

    override fun onConversationUpdate() {
        _conversationTick.update { it + 1 }
    }

    override fun onAccountUpdate() {
        _accountTick.update { it + 1 }
    }

    override fun onRosterUpdate() {
        _rosterTick.update { it + 1 }
        _conversationTick.update { it + 1 }
    }

    override fun onMucRosterUpdate() {
        _rosterTick.update { it + 1 }
        _conversationTick.update { it + 1 }
    }

    override fun OnUpdateBlocklist(status: OnUpdateBlocklist.Status) {
        _rosterTick.update { it + 1 }
        _conversationTick.update { it + 1 }
    }

    override fun onKeyStatusUpdated(status: AxolotlService.FetchStatus?) {
        _conversationTick.update { it + 1 }
    }

    override fun onCaptchaRequested(account: Account, data: Data, captcha: Bitmap) {
        _captchaChallenge.tryEmit(
            CaptchaChallenge(
                accountJid = account.jid.asBareJid().toString(),
                data = data,
                bitmap = captcha,
            )
        )
    }

    override fun onShowErrorToast(resId: Int) {
        _errorToastRes.tryEmit(resId)
    }
}
