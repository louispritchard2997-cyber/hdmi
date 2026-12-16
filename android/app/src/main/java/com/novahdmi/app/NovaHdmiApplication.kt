package com.novahdmi.app

import android.app.Application
import com.novahdmi.app.data.NovaHdmiRepository
import com.novahdmi.app.discovery.NetworkDiscoveryEngine
import com.novahdmi.app.switching.HdmiSwitchCoordinator

class NovaHdmiApplication : Application() {

    lateinit var repository: NovaHdmiRepository
        private set

    lateinit var discoveryEngine: NetworkDiscoveryEngine
        private set

    lateinit var switchCoordinator: HdmiSwitchCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        repository = NovaHdmiRepository(applicationContext)
        discoveryEngine = NetworkDiscoveryEngine(applicationContext)
        switchCoordinator = HdmiSwitchCoordinator(applicationContext, repository)
    }
}
