package com.example.camera.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.camera.model.LensCapabilityChoice
import com.example.camera.model.PoseTemplate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.frameLockDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "framelock_prefs"
)

data class StoredCameraPreferences(
    val lensChoice: LensCapabilityChoice = LensCapabilityChoice.STANDARD_SINGLE,
    val setupCompleted: Boolean = false,
    val poseTemplate: PoseTemplate = PoseTemplate.AUTO_SCENE
)

class TierPreferencesRepository(private val context: Context) {

    private object Keys {
        val LENS_CHOICE = stringPreferencesKey("lens_capability_choice")
        val SETUP_COMPLETED = booleanPreferencesKey("lens_setup_completed")
        val POSE_TEMPLATE = stringPreferencesKey("pose_template")
    }

    val preferencesFlow: Flow<StoredCameraPreferences> = context.frameLockDataStore.data.map { prefs ->
        val choiceName = prefs[Keys.LENS_CHOICE]
        val lensChoice = LensCapabilityChoice.entries.firstOrNull { it.name == choiceName }
            ?: LensCapabilityChoice.STANDARD_SINGLE
        val poseName = prefs[Keys.POSE_TEMPLATE]
        val poseTemplate = PoseTemplate.entries.firstOrNull { it.name == poseName }
            ?: PoseTemplate.AUTO_SCENE
        StoredCameraPreferences(
            lensChoice = lensChoice,
            setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
            poseTemplate = poseTemplate
        )
    }

    suspend fun saveLensChoice(choice: LensCapabilityChoice) {
        context.frameLockDataStore.edit { prefs ->
            prefs[Keys.LENS_CHOICE] = choice.name
            prefs[Keys.SETUP_COMPLETED] = true
        }
    }

    suspend fun savePoseTemplate(template: PoseTemplate) {
        context.frameLockDataStore.edit { prefs ->
            prefs[Keys.POSE_TEMPLATE] = template.name
        }
    }
}
