package com.example

import android.app.Application
import com.example.skyagent.ai.MultiProviderApiClient
import com.example.skyagent.core.AgentLoopController
import com.example.skyagent.data.SettingsRepository

class SkyAgentApp : Application() {

    lateinit var settingsRepository: SettingsRepository
        private set

    lateinit var apiClient: MultiProviderApiClient
        private set

    lateinit var agentController: AgentLoopController
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        settingsRepository = SettingsRepository(this)
        apiClient = MultiProviderApiClient()
        agentController = AgentLoopController(
            settingsRepository = settingsRepository,
            apiClient = apiClient
        )
    }

    companion object {
        lateinit var instance: SkyAgentApp
            private set
    }
}
