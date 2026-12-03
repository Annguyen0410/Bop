package com.example.twoaccmess.live.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface LiveSlotRepository {
    val slots: Flow<List<LiveSlot>>
    suspend fun save(slots: List<LiveSlot>)
}

class DataStoreLiveSlotRepository(
    private val dataStore: DataStore<Preferences>,
) : LiveSlotRepository {

    override val slots: Flow<List<LiveSlot>> = dataStore.data.map { prefs ->
        LiveSlotCodec.decode(prefs[SlotsKey])
    }

    override suspend fun save(slots: List<LiveSlot>) {
        val encoded = LiveSlotCodec.encode(slots)
        dataStore.edit { prefs ->
            if (encoded.isEmpty()) {
                prefs.remove(SlotsKey)
            } else {
                prefs[SlotsKey] = encoded
            }
        }
    }

    private companion object {
        val SlotsKey = stringPreferencesKey("live_slots")
    }
}
