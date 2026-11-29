package com.dda.livetransit.ui.favorites

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.favDataStore by preferencesDataStore("dda_favorites")

@Singleton
class FavoritesRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private val key = stringSetPreferencesKey("favorites")
    val favorites: Flow<Set<String>> = context.favDataStore.data.map { it[key] ?: emptySet() }
    suspend fun toggle(item: String) { context.favDataStore.edit { p -> val cur = p[key]?.toMutableSet() ?: mutableSetOf(); if (!cur.add(item)) cur.remove(item); p[key]=cur } }
}
