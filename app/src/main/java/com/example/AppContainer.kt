package com.example

import android.content.Context
import com.example.data.import.AudioImporter
import com.example.data.import.DemoTrackSeeder
import com.example.data.local.BeatzDatabase
import com.example.data.preferences.PlayerPreferencesRepository
import com.example.data.repository.BeatzRepository
import com.example.playback.PlaybackController

class AppContainer(context: Context) {
    private val database = BeatzDatabase.getInstance(context)
    val preferencesRepository = PlayerPreferencesRepository(context)
    val repository = BeatzRepository(database.beatzDao())
    val audioImporter = AudioImporter(context, repository)
    val demoTrackSeeder = DemoTrackSeeder(context, repository)
    val playbackController = PlaybackController(context)
}
