package com.example.twoaccmess.live.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/** Một DataStore duy nhất cho toàn bộ ứng dụng (không cần backend). */
val Context.liveQuadPreferences: DataStore<Preferences> by preferencesDataStore(
    name = "livequad_preferences",
)
