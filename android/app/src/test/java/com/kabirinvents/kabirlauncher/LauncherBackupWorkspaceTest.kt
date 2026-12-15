package com.kabirinvents.kabirlauncher

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherBackupWorkspaceTest {
    @Test fun latestClockAndBatteryStylesPassBackupWorkspaceValidation() {
        val workspace = JSONArray()
            .put(JSONObject().put("id", "clock").put("kind", "clock").put("style", 57))
            .put(JSONObject().put("id", "battery").put("kind", "battery").put("style", 57))

        LauncherBackup.validateWorkspace(JSONObject().put("workspace_v2", workspace.toString()))
    }

    @Test fun backupWorkspaceValidationRejectsStylesBeyondCurrentRegistry() {
        val workspace = JSONArray().put(JSONObject().put("id", "clock").put("kind", "clock").put("style", 58))
        val error = runCatching {
            LauncherBackup.validateWorkspace(JSONObject().put("workspace_v2", workspace.toString()))
        }.exceptionOrNull()

        assertTrue("style 58 must be rejected for clock widgets", error != null)
    }

    @Test fun newProductivityWidgetsRemainValidInHomeModeBackups() {
        val workspace = JSONArray()
            .put(JSONObject().put("id", "timer-id").put("kind", "timer").put("settingsJson", TimerWidgetSettings().toJson().toString()))
            .put(JSONObject().put("id", "countdown-id").put("kind", "countdown").put("settingsJson", CountdownWidgetSettings().toJson().toString()))
            .put(JSONObject().put("id", "note-id").put("kind", "quick_note").put("settingsJson", QuickNoteWidgetSettings().toJson().toString()))

        LauncherBackup.validateWorkspace(JSONObject().put("workspace_v2", workspace.toString()))
    }
}
