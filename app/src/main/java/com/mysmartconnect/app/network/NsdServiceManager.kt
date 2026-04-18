package com.mysmartconnect.app.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.mysmartconnect.app.model.DeviceInfo
import com.mysmartconnect.app.util.NetworkUtils
import java.net.InetAddress

class NsdServiceManager(
    private val context: Context,
    private val servicePort: Int,
    private val localServiceName: String,
    private val onDeviceFound: (DeviceInfo) -> Unit,
    private val onError: (String) -> Unit,
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val serviceType = "_smartconnect._tcp."
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null

    fun start() {
        registerLocalService()
        discoverServices()
    }

    fun stop() {
        discoveryListener?.let { nsdManager.stopServiceDiscovery(it) }
        registrationListener?.let { nsdManager.unregisterService(it) }
    }

    private fun registerLocalService() {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = localServiceName
            serviceType = this@NsdServiceManager.serviceType
            port = servicePort
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) {}
            override fun onRegistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                onError("Service registration failed: $errorCode")
            }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, errorCode: Int) {
                onError("Service unregistration failed: $errorCode")
            }
        }

        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
    }

    private fun discoverServices() {
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                onError("Discovery failed to start: $errorCode")
                nsdManager.stopServiceDiscovery(this)
            }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                onError("Discovery failed to stop: $errorCode")
                nsdManager.stopServiceDiscovery(this)
            }
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType != this@NsdServiceManager.serviceType) return
                if (service.serviceName == localServiceName) return
                resolveService(service)
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
        }

        nsdManager.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
    }

    private fun resolveService(serviceInfo: NsdServiceInfo) {
        nsdManager.resolveService(serviceInfo, object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                onError("Resolve failed: $errorCode")
            }

            override fun onServiceResolved(resolvedInfo: NsdServiceInfo) {
                val host: InetAddress? = resolvedInfo.host
                val ipAddress = host?.hostAddress ?: return

                val localIp = NetworkUtils.getLocalIpAddress()
                if (ipAddress == localIp) return

                val name = resolvedInfo.serviceName
                val displayName = name.removePrefix("SmartConnect-")
                onDeviceFound(DeviceInfo(name, displayName, ipAddress, resolvedInfo.port))
            }
        })
    }
}
