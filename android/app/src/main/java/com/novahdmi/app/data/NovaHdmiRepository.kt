package com.novahdmi.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.novahdmi.app.model.AppPreferences
import com.novahdmi.app.model.DefaultPresets
import com.novahdmi.app.model.HdmiSource
import com.novahdmi.app.model.TvControllerProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.novaDataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_hdmi_store")

class NovaHdmiRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val sourcesKey = stringPreferencesKey("hdmi_sources_json")
    private val controllersKey = stringPreferencesKey("tv_controllers_json")
    private val preferencesKey = stringPreferencesKey("app_preferences_json")

    private val securePrefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "nova_hdmi_secrets",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            // Fallback only if hardware KeyStore is broken on an old custom ROM
            context.getSharedPreferences("nova_hdmi_secrets_fallback", Context.MODE_PRIVATE)
        }
    }

    val sourcesFlow: Flow<List<HdmiSource>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[sourcesKey]
        if (raw.isNullOrBlank()) {
            DefaultPresets.initialSources()
        } else {
            runCatching { json.decodeFromString<List<HdmiSource>>(raw) }
                .getOrElse { DefaultPresets.initialSources() }
        }
    }

    val controllersFlow: Flow<List<TvControllerProfile>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[controllersKey]
        if (raw.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<TvControllerProfile>>(raw) }
                .getOrElse { emptyList() }
        }
    }

    val preferencesFlow: Flow<AppPreferences> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[preferencesKey]
        if (raw.isNullOrBlank()) {
            AppPreferences()
        } else {
            runCatching { json.decodeFromString<AppPreferences>(raw) }
                .getOrElse { AppPreferences() }
        }
    }

    suspend fun getSourcesSnapshot(): List<HdmiSource> = sourcesFlow.first()

    suspend fun getControllersSnapshot(): List<TvControllerProfile> = controllersFlow.first()

    suspend fun getPreferencesSnapshot(): AppPreferences = preferencesFlow.first()

    suspend fun saveSources(sources: List<HdmiSource>) {
        context.novaDataStore.edit { prefs ->
            prefs[sourcesKey] = json.encodeToString(sources.sortedBy { it.sortOrder })
        }
    }

    suspend fun upsertSource(source: HdmiSource) {
        val current = getSourcesSnapshot().toMutableList()
        val idx = current.indexOfFirst { it.id == source.id }
        if (idx >= 0) {
            current[idx] = source
        } else {
            current.add(source.copy(sortOrder = current.size))
        }
        saveSources(current)
    }

    suspend fun deleteSource(sourceId: String) {
        val current = getSourcesSnapshot().filterNot { it.id == sourceId }
        saveSources(current)
    }

    suspend fun markSourceUsed(sourceId: String) {
        val now = System.currentTimeMillis()
        val current = getSourcesSnapshot().map {
            if (it.id == sourceId) it.copy(lastUsedEpochMs = now) else it
        }
        saveSources(current)
    }

    suspend fun toggleFavorite(sourceId: String) {
        val current = getSourcesSnapshot().map {
            if (it.id == sourceId) it.copy(isFavorite = !it.isFavorite) else it
        }
        saveSources(current)
    }

    suspend fun saveControllers(controllers: List<TvControllerProfile>) {
        context.novaDataStore.edit { prefs ->
            prefs[controllersKey] = json.encodeToString(controllers)
        }
    }

    suspend fun upsertController(controller: TvControllerProfile) {
        val current = getControllersSnapshot().toMutableList()
        val idx = current.indexOfFirst { it.id == controller.id }
        if (idx >= 0) current[idx] = controller else current.add(controller)
        saveControllers(current)
    }

    suspend fun deleteController(controllerId: String) {
        saveControllers(getControllersSnapshot().filterNot { it.id == controllerId })
        clearControllerToken(controllerId)
    }

    suspend fun savePreferences(preferences: AppPreferences) {
        context.novaDataStore.edit { prefs ->
            prefs[preferencesKey] = json.encodeToString(preferences)
        }
    }

    // Encrypted credential / pairing token storage
    fun saveControllerToken(controllerId: String, token: String) {
        securePrefs.edit().putString("token_$controllerId", token).apply()
    }

    fun getControllerToken(controllerId: String): String {
        return securePrefs.getString("token_$controllerId", "") ?: ""
    }

    fun clearControllerToken(controllerId: String) {
        securePrefs.edit().remove("token_$controllerId").apply()
    }

    fun saveAndroidTvClientKeyPair(pemPrivateKey: String, pemCert: String) {
        securePrefs.edit()
            .putString("atv_priv_key", pemPrivateKey)
            .putString("atv_cert", pemCert)
            .apply()
    }

    fun getAndroidTvClientKeyPair(): Pair<String, String>? {
        val key = securePrefs.getString("atv_priv_key", null) ?: return null
        val cert = securePrefs.getString("atv_cert", null) ?: return null
        return key to cert
    }
}
