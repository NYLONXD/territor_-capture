package com.genoma.territoryconqueror.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

// One DataStore instance per file for the whole process (required by DataStore).
internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")
internal val Context.statsDataStore: DataStore<Preferences> by preferencesDataStore(name = "stats")
internal val Context.profileDataStore: DataStore<Preferences> by preferencesDataStore(name = "profile")
