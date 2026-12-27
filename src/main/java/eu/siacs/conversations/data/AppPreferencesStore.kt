package eu.siacs.conversations.data

import android.content.Context
import android.content.SharedPreferences
import androidx.preference.PreferenceManager
import eu.siacs.conversations.AppSettings
import eu.siacs.conversations.crypto.OmemoSetting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(val prefValue: String) {
    SYSTEM("automatic"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromPref(value: String?): ThemeMode = when (value) {
            "light" -> LIGHT
            "dark" -> DARK
            else -> SYSTEM
        }
    }
}

data class AppPreferencesState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColors: Boolean = false,
    val readReceipts: Boolean = true,
    val typingIndicators: Boolean = true,
    val notificationsVibrate: Boolean = true,
    val enterIsSend: Boolean = false,
    val largeFont: Boolean = false,
    val autoDeleteDays: Int = 0,
    val advancedModeEnabled: Boolean = false,
    val useTor: Boolean = false,
    val requireTls13: Boolean = true,
    val showConnectionOptions: Boolean = false,
    val blindTrustEnabled: Boolean = true,
)

object AppPreferencesStore {
    const val KEY_ADVANCED_MODE = "snikket_advanced_mode_enabled"

    private var initialized = false
    private val _state = MutableStateFlow(AppPreferencesState())
    val state: StateFlow<AppPreferencesState> = _state.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { prefs, _ ->
        _state.value = readState(prefs)
    }

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        val appContext = context.applicationContext
        val prefs = PreferenceManager.getDefaultSharedPreferences(appContext)
        // Ensure silent automatic OMEMO defaults on first launch
        if (!prefs.contains(AppSettings.OMEMO)) {
            prefs.edit()
                .putString(AppSettings.OMEMO, "default_on")
                .putBoolean(AppSettings.BLIND_TRUST_BEFORE_VERIFICATION, true)
                .apply()
        }
        OmemoSetting.load(appContext)
        _state.value = readState(prefs)
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    private fun readState(prefs: SharedPreferences): AppPreferencesState {
        return AppPreferencesState(
            themeMode = ThemeMode.fromPref(prefs.getString(AppSettings.THEME, "automatic")),
            dynamicColors = prefs.getBoolean(AppSettings.DYNAMIC_COLORS, false),
            readReceipts = prefs.getBoolean(AppSettings.READ_RECEIPTS, true),
            typingIndicators = prefs.getBoolean(AppSettings.SEND_CHAT_STATES, true),
            notificationsVibrate = prefs.getBoolean(AppSettings.NOTIFICATION_VIBRATE, true),
            enterIsSend = prefs.getBoolean("enter_is_send", false),
            largeFont = prefs.getBoolean(AppSettings.LARGE_FONT, false),
            autoDeleteDays = prefs.getString(AppSettings.AUTOMATIC_MESSAGE_DELETION, "0")
                ?.toIntOrNull() ?: 0,
            advancedModeEnabled = prefs.getBoolean(KEY_ADVANCED_MODE, false),
            useTor = prefs.getBoolean(AppSettings.USE_TOR, false),
            requireTls13 = prefs.getBoolean(AppSettings.REQUIRE_TLS_V1_3, true),
            showConnectionOptions = prefs.getBoolean(AppSettings.SHOW_CONNECTION_OPTIONS, false),
            blindTrustEnabled = prefs.getBoolean(AppSettings.BLIND_TRUST_BEFORE_VERIFICATION, true),
        )
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putString(AppSettings.THEME, mode.prefValue)
            .apply()
    }

    fun setDynamicColors(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.DYNAMIC_COLORS, enabled)
            .apply()
    }

    fun setReadReceipts(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.READ_RECEIPTS, enabled)
            .apply()
    }

    fun setTypingIndicators(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.SEND_CHAT_STATES, enabled)
            .apply()
    }

    fun setNotificationsVibrate(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.NOTIFICATION_VIBRATE, enabled)
            .apply()
    }

    fun setEnterIsSend(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean("enter_is_send", enabled)
            .apply()
    }

    fun setLargeFont(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.LARGE_FONT, enabled)
            .apply()
    }

    fun setAdvancedMode(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(KEY_ADVANCED_MODE, enabled)
            .apply()
    }

    fun setUseTor(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.USE_TOR, enabled)
            .apply()
    }

    fun setRequireTls13(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.REQUIRE_TLS_V1_3, enabled)
            .apply()
    }

    fun setShowConnectionOptions(context: Context, enabled: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(AppSettings.SHOW_CONNECTION_OPTIONS, enabled)
            .apply()
    }

    private const val KEY_SNOOZED_UPDATE_VERSION_CODE = "snikket_snoozed_update_version_code"
    private const val KEY_LAST_UPDATE_CHECK_MS = "snikket_last_update_check_ms"
    private const val KEY_INITIAL_PERMISSIONS_PROMPT_COMPLETED = "snikket_initial_permissions_prompt_completed"

    fun hasCompletedInitialPermissionsPrompt(context: Context): Boolean =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .getBoolean(KEY_INITIAL_PERMISSIONS_PROMPT_COMPLETED, false)

    fun setInitialPermissionsPromptCompleted(context: Context, completed: Boolean) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putBoolean(KEY_INITIAL_PERMISSIONS_PROMPT_COMPLETED, completed)
            .apply()
    }

    fun getSnoozedUpdateVersionCode(context: Context): Int =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .getInt(KEY_SNOOZED_UPDATE_VERSION_CODE, 0)

    fun setSnoozedUpdateVersionCode(context: Context, versionCode: Int) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putInt(KEY_SNOOZED_UPDATE_VERSION_CODE, versionCode)
            .apply()
    }

    fun getLastUpdateCheckEpochMs(context: Context): Long =
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .getLong(KEY_LAST_UPDATE_CHECK_MS, 0L)

    fun setLastUpdateCheckEpochMs(context: Context, epochMs: Long) {
        PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
            .edit()
            .putLong(KEY_LAST_UPDATE_CHECK_MS, epochMs)
            .apply()
    }
}
