package com.android5.ai

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class SettingsManager(context: Context) {
    private val appContext = context.applicationContext

    init {
        if (_prefs == null) {
            _prefs = context.applicationContext.getSharedPreferences("ai_chat_prefs", Context.MODE_PRIVATE)
            _gson = Gson()
            _showThinkingState = mutableStateOf(_prefs!!.getBoolean("show_thinking", false))
            _showToolOutputState = mutableStateOf(_prefs!!.getBoolean("show_tool_output", true))
            _webSearchState = mutableStateOf(_prefs!!.getBoolean("web_search_enabled", false))
            val theme = AppearanceOptions.theme(_prefs!!.getString("theme_mode", "dynamic") ?: "dynamic")
            _themeModeState = mutableStateOf(theme)
            _prefs!!.edit().putString("theme_mode", theme).apply()
            _bubbleStyleState = mutableStateOf(AppearanceOptions.bubble(_prefs!!.getString("bubble_style", "tonal") ?: "tonal"))
            _updateChannelState = mutableStateOf(UpdateChannels.normalize(_prefs!!.getString("update_channel", BuildConfig.UPDATE_CHANNEL) ?: BuildConfig.UPDATE_CHANNEL))

            // A provider can be retired in a later release; fall back to the default
            // one so the app never points at an endpoint that no longer exists.
            val storedProvider = _prefs!!.getString("selected_provider", "OpenRouter")
            val customProviders = customProviders
            if (storedProvider != null &&
                Providers.ALL.none { it.name == storedProvider } &&
                customProviders.none { it.name == storedProvider }
            ) {
                _prefs!!.edit()
                    .putString("selected_provider", "OpenRouter")
                    .putString("selected_model", Providers.defaultModel("OpenRouter"))
                    .apply()
            }
        }
    }

    fun getApiKey(provider: String): String? {
        if (provider == ChatGptOAuth.PROVIDER) return null
        val raw = _prefs!!.getString("api_key_${provider.lowercase()}", null)
        if (!raw.isNullOrBlank()) {
            val decrypted = KeyStoreHelper.decrypt(raw)
            // Auto-migrate legacy unencrypted keys
            if (!raw.startsWith("enc:v1:") && !decrypted.isNullOrBlank()) {
                setApiKey(provider, decrypted)
            }
            return decrypted
        }
        // Fallback to legacy key if provider matches selectedProvider
        val legacy = _prefs!!.getString("api_key", null)
        if (provider.equals(selectedProvider, ignoreCase = true) && !legacy.isNullOrBlank()) {
            val decrypted = KeyStoreHelper.decrypt(legacy)
            if (!legacy.startsWith("enc:v1:") && !decrypted.isNullOrBlank()) {
                setApiKey(provider, decrypted)
            }
            return decrypted
        }
        return null
    }

    fun setApiKey(provider: String, key: String?): Boolean {
        if (provider == ChatGptOAuth.PROVIDER) return key.isNullOrBlank()
        val edit = _prefs!!.edit()
        val keyName = "api_key_${provider.lowercase()}"
        if (key.isNullOrBlank()) {
            edit.remove(keyName)
        } else {
            val encrypted = KeyStoreHelper.encrypt(key.trim())
            if (encrypted.isNullOrBlank()) {
                // Encryption failed: do not store the key in plaintext.
                return false
            }
            edit.putString(keyName, encrypted)
        }
        if (provider.equals(selectedProvider, ignoreCase = true)) {
            if (key.isNullOrBlank()) {
                edit.remove("api_key")
            } else {
                val encrypted = KeyStoreHelper.encrypt(key.trim())
                if (encrypted.isNullOrBlank()) {
                    return false
                }
                edit.putString("api_key", encrypted)
            }
        }
        edit.apply()
        return true
    }

    fun hasStoredApiKey(provider: String): Boolean =
        provider != ChatGptOAuth.PROVIDER && !_prefs!!.getString("api_key_${provider.lowercase()}", null).isNullOrBlank()

    fun hasApiKey(provider: String): Boolean = if (provider == ChatGptOAuth.PROVIDER) ChatGptAuth.get(appContext).usable else !getApiKey(provider).isNullOrBlank()

    fun getAllConfiguredProviders(): List<String> =
        (Providers.ALL.map { it.name } + customProviders.map { it.name }).filter { hasApiKey(it) }

    /**
     * Providers the user added themselves, in the order they added them. They
     * live alongside the built-in ones everywhere a provider name is used — the
     * key store already keys off the name, so a custom provider's key is stored
     * and migrated like any other.
     */
    var customProviders: List<Providers.Custom>
        get() {
            val json = _prefs!!.getString("custom_providers", null) ?: return emptyList()
            val type = object : TypeToken<List<Providers.Custom>>() {}.type
            return try {
                _gson!!.fromJson<List<Providers.Custom>>(json, type) ?: emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }
        set(value) {
            _prefs!!.edit().putString("custom_providers", _gson!!.toJson(value)).apply()
        }

    var apiKey: String?
        get() = getApiKey(selectedProvider)
        set(value) { setApiKey(selectedProvider, value) }

    // Copy sets: SharedPreferences must not have its returned set mutated.
    var favoriteModels: Set<String>
        get() = _prefs!!.getStringSet("favorite_models", emptySet())?.toSet() ?: emptySet()
        set(value) = _prefs!!.edit().putStringSet("favorite_models", value.toSet()).apply()

    var selectedModel: String
        get() = _prefs!!.getString("selected_model", "google/gemini-2.0-flash-lite-preview-02-05:free") ?: "google/gemini-2.0-flash-lite-preview-02-05:free"
        set(value) = _prefs!!.edit().putString("selected_model", value).apply()

    var selectedProvider: String
        get() = _prefs!!.getString("selected_provider", "OpenRouter") ?: "OpenRouter"
        set(value) {
            // Migrate a legacy key for the outgoing provider before switching.
            getApiKey(selectedProvider)
            val storedKey = _prefs!!.getString("api_key_${value.lowercase()}", null)
            val currentKey = storedKey?.let { KeyStoreHelper.decrypt(it) }
            _prefs!!.edit().putString("selected_provider", value).apply()
            if (!currentKey.isNullOrBlank()) {
                setApiKey(value, currentKey)
            } else {
                // Do not let the previous provider's legacy key be used for this one.
                _prefs!!.edit().remove("api_key").apply()
            }
        }

    var customInstructions: String
        get() = _prefs!!.getString("custom_instructions", "") ?: ""
        set(value) = _prefs!!.edit().putString("custom_instructions", value).apply()

    var aiMemory: String
        get() = _prefs!!.getString("ai_memory", "") ?: ""
        set(value) = _prefs!!.edit().putString("ai_memory", value).apply()

    var agentMemory: String
        get() = _prefs!!.getString("agent_memory", "") ?: ""
        set(value) = _prefs!!.edit().putString("agent_memory", value).apply()

    var googleIcon: String?
        get() = _prefs!!.getString("google_icon", null)
        set(value) = _prefs!!.edit().putString("google_icon", value).apply()

    var openaiIcon: String?
        get() = _prefs!!.getString("openai_icon", null)
        set(value) = _prefs!!.edit().putString("openai_icon", value).apply()

    var openrouterIcon: String?
        get() = _prefs!!.getString("openrouter_icon", null)
        set(value) = _prefs!!.edit().putString("openrouter_icon", value).apply()

    var groqIcon: String?
        get() = _prefs!!.getString("groq_icon", null)
        set(value) = _prefs!!.edit().putString("groq_icon", value).apply()

    var deepseekIcon: String?
        get() = _prefs!!.getString("deepseek_icon", null)
        set(value) = _prefs!!.edit().putString("deepseek_icon", value).apply()

    var claudeIcon: String?
        get() = _prefs!!.getString("claude_icon", null)
        set(value) = _prefs!!.edit().putString("claude_icon", value).apply()

    var mistralIcon: String?
        get() = _prefs!!.getString("mistral_icon", null)
        set(value) = _prefs!!.edit().putString("mistral_icon", value).apply()

    var grokIcon: String?
        get() = _prefs!!.getString("grok_icon", null)
        set(value) = _prefs!!.edit().putString("grok_icon", value).apply()

    var iconBaseUrl: String
        get() = _prefs!!.getString("icon_base_url", "https://raw.githubusercontent.com/android5/ai-chat/main/") ?: "https://raw.githubusercontent.com/android5/ai-chat/main/"
        set(value) = _prefs!!.edit().putString("icon_base_url", value).apply()

    // Model parameters
    var temperature: Float
        get() = _prefs!!.getFloat("param_temperature", 0.7f)
        set(value) = _prefs!!.edit().putFloat("param_temperature", value).apply()

    var topP: Float
        get() = _prefs!!.getFloat("param_top_p", 1.0f)
        set(value) = _prefs!!.edit().putFloat("param_top_p", value).apply()

    var maxTokens: Int
        get() = _prefs!!.getInt("param_max_tokens", 4096)
        set(value) = _prefs!!.edit().putInt("param_max_tokens", value).apply()

    var frequencyPenalty: Float
        get() = _prefs!!.getFloat("param_frequency_penalty", 0.0f)
        set(value) = _prefs!!.edit().putFloat("param_frequency_penalty", value).apply()

    var presencePenalty: Float
        get() = _prefs!!.getFloat("param_presence_penalty", 0.0f)
        set(value) = _prefs!!.edit().putFloat("param_presence_penalty", value).apply()

    var streamingEnabled: Boolean
        get() = _prefs!!.getBoolean("streaming_enabled", true)
        set(value) = _prefs!!.edit().putBoolean("streaming_enabled", value).apply()

    var showThinking: Boolean
        get() = _showThinkingState!!.value
        set(value) {
            _showThinkingState!!.value = value
            _prefs!!.edit().putBoolean("show_thinking", value).apply()
        }

    var showToolOutput: Boolean
        get() = _showToolOutputState!!.value
        set(value) {
            _showToolOutputState!!.value = value
            _prefs!!.edit().putBoolean("show_tool_output", value).apply()
        }

    var webSearchEnabled: Boolean
        get() = _webSearchState!!.value
        set(value) {
            _webSearchState!!.value = value
            _prefs!!.edit().putBoolean("web_search_enabled", value).apply()
        }

    /** Whether the assistant may run native tools, including shell commands. */
    var toolsEnabled: Boolean
        get() = _prefs!!.getBoolean("tools_enabled", true)
        set(value) = _prefs!!.edit().putBoolean("tools_enabled", value).apply()

    var mcpEndpoints: List<String>
        get() = _prefs!!.getString("mcp_endpoint", "").orEmpty().lineSequence()
            .filter(McpClient::valid).distinct().toList()
        set(value) = _prefs!!.edit().putString("mcp_endpoint", value.distinct().joinToString("\n")).apply()

    var disabledTools: Set<String>
        get() = _prefs!!.getStringSet("disabled_tools", emptySet())!!.toSet()
        set(value) = _prefs!!.edit().putStringSet("disabled_tools", value.toSet()).apply()

    val hasEnabledTools: Boolean
        get() = toolsEnabled && (AiTools.names.any { ToolPolicy.isAllowed(it, true, disabledTools) } ||
            (mcpEndpoints.isNotEmpty() && McpClient.names.any { it !in disabledTools }))

    fun requireToolEnabled(name: String) = ToolPolicy.requireAllowed(name, toolsEnabled, disabledTools)

    var themeMode: String
        get() = _themeModeState!!.value
        set(value) {
            val normalized = AppearanceOptions.theme(value)
            _themeModeState!!.value = normalized
            _prefs!!.edit().putString("theme_mode", normalized).apply()
        }

    var backupIncludeChats: Boolean
        get() = _prefs!!.getBoolean("backup_chats", true)
        set(value) { _prefs!!.edit().putBoolean("backup_chats", value).apply() }
    var backupIncludeImages: Boolean
        get() = _prefs!!.getBoolean("backup_images", true)
        set(value) { _prefs!!.edit().putBoolean("backup_images", value).apply() }
    var backupIncludeKeys: Boolean
        get() = _prefs!!.getBoolean("backup_keys", false)
        set(value) { _prefs!!.edit().putBoolean("backup_keys", value).apply() }

    var bubbleStyle: String
        get() = _bubbleStyleState!!.value
        set(value) {
            val normalized = AppearanceOptions.bubble(value)
            _bubbleStyleState!!.value = normalized
            _prefs!!.edit().putString("bubble_style", normalized).apply()
        }

    var updateChannel: String
        get() = _updateChannelState!!.value
        set(value) {
            val normalized = UpdateChannels.normalize(value)
            _updateChannelState!!.value = normalized
            _prefs!!.edit().putString("update_channel", normalized).apply()
        }

    fun activityThemeStyle(): Int = R.style.Theme_AIChat

    var currentConversationId: String?
        get() = _prefs!!.getString("current_conv_id", null)
        set(value) = _prefs!!.edit().putString("current_conv_id", value).apply()


    val isSetupComplete: Boolean
        get() = !apiKey.isNullOrBlank() ||
            Providers.ALL.any { hasApiKey(it.name) } ||
            customProviders.any { hasApiKey(it.name) }

    companion object {
        private var _prefs: SharedPreferences? = null
        private var _gson: Gson? = null
        private var _showThinkingState: MutableState<Boolean>? = null
        private var _showToolOutputState: MutableState<Boolean>? = null
        private var _webSearchState: MutableState<Boolean>? = null
        private var _bubbleStyleState: MutableState<String>? = null
        private var _updateChannelState: MutableState<String>? = null
        private var _themeModeState: MutableState<String>? = null
    }
}
