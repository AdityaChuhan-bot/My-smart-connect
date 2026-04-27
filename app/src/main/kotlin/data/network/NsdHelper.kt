package data.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import androidx.annotation.RequiresApi

interface NsdCallback {
    fun onDeviceDiscovered(deviceName: String, ip: String, port: Int)
    fun onDeviceResolved(deviceName: String, ip: String, port: Int)
    fun onDiscoveryStarted()
    fun onDiscoveryStopped()
    fun onError(errorCode: Int, errorMessage: String)
}

class NsdHelper(
    private val context: Context,
    private val callback: NsdCallback
) {
    private val nsdManager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private val SERVICE_TYPE = "_peerdrop._tcp."
    private val SERVICE_NAME = "PeerDrop-${android.os.Build.MODEL}"
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private val resolveListeners = mutableMapOf<String, NsdManager.ResolveListener>()

    fun registerService(port: Int) {
        val serviceInfo = NsdServiceInfo().apply {
            serviceName = SERVICE_NAME
            serviceType = SERVICE_TYPE
            this.port = port
        }

        registrationListener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                println("[NsdHelper] Service registered: ${nsdServiceInfo.serviceName}")
            }

            override fun onRegistrationFailed(nsdServiceInfo: NsdServiceInfo, errorCode: Int) {
                System.err.println("[NsdHelper] Registration failed: $errorCode")
                callback.onError(errorCode, "Registration failed")
            }

            override fun onServiceUnregistered(nsdServiceInfo: NsdServiceInfo) {
                println("[NsdHelper] Service unregistered")
            }

            override fun onUnregistrationFailed(nsdServiceInfo: NsdServiceInfo, errorCode: Int) {
                System.err.println("[NsdHelper] Unregistration failed: $errorCode")
            }
        }

        nsdManager.registerService(serviceInfo, NsdManager.PROTOCOL_DNS_SD, registrationListener)
    }

    fun startDiscovery() {
        discoveryListener = object : NsdManager.DiscoveryListener {
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                System.err.println("[NsdHelper] Discovery start failed: $errorCode")
                callback.onError(errorCode, "Discovery start failed")
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                System.err.println("[NsdHelper] Discovery stop failed: $errorCode")
                callback.onError(errorCode, "Discovery stop failed")
            }

            override fun onDiscoveryStarted(serviceType: String) {
                println("[NsdHelper] Discovery started for $serviceType")
                callback.onDiscoveryStarted()
            }

            override fun onDiscoveryStopped(serviceType: String) {
                println("[NsdHelper] Discovery stopped for $serviceType")
                callback.onDiscoveryStopped()
            }

            override fun onServiceFound(nsdServiceInfo: NsdServiceInfo) {
                println("[NsdHelper] Service found: ${nsdServiceInfo.serviceName}")
                if (nsdServiceInfo.serviceName != SERVICE_NAME) {
                    callback.onDeviceDiscovered(
                        nsdServiceInfo.serviceName,
                        nsdServiceInfo.host?.hostAddress ?: "0.0.0.0",
                        nsdServiceInfo.port
                    )
                    resolveService(nsdServiceInfo)
                }
            }

            override fun onServiceLost(nsdServiceInfo: NsdServiceInfo) {
                println("[NsdHelper] Service lost: ${nsdServiceInfo.serviceName}")
                resolveListeners.remove(nsdServiceInfo.serviceName)?.let {
                    try {
                        nsdManager.stopServiceResolution(it)
                    } catch (e: Exception) {
                        System.err.println("[NsdHelper] Error stopping resolution: ${e.message}")
                    }
                }
            }
        }

        nsdManager.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, discoveryListener)
    }

    private fun resolveService(nsdServiceInfo: NsdServiceInfo) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(nsdServiceInfo: NsdServiceInfo, errorCode: Int) {
                System.err.println("[NsdHelper] Resolution failed for ${nsdServiceInfo.serviceName}: $errorCode")
                callback.onError(errorCode, "Service resolution failed")
            }

            override fun onServiceResolved(nsdServiceInfo: NsdServiceInfo) {
                println("[NsdHelper] Service resolved: ${nsdServiceInfo.serviceName}")
                val ip = nsdServiceInfo.host?.hostAddress
                if (ip != null) {
                    callback.onDeviceResolved(nsdServiceInfo.serviceName, ip, nsdServiceInfo.port)
                }
            }
        }

        resolveListeners[nsdServiceInfo.serviceName] = resolveListener
        nsdManager.resolveService(nsdServiceInfo, resolveListener)
    }

    fun stopDiscovery() {
        try {
            discoveryListener?.let {
                nsdManager.stopServiceDiscovery(it)
            }
        } catch (e: Exception) {
            System.err.println("[NsdHelper] Error stopping discovery: ${e.message}")
        }
    }

    fun unregisterService() {
        try {
            registrationListener?.let {
                nsdManager.unregisterService(it)
            }
        } catch (e: Exception) {
            System.err.println("[NsdHelper] Error unregistering service: ${e.message}")
        }
    }

    fun cleanup() {
        stopDiscovery()
        unregisterService()
        resolveListeners.values.forEach { listener ->
            try {
                // NsdManager doesn't provide direct access to remove individual resolve listeners
                // They will be cleaned up automatically when discovery stops
            } catch (e: Exception) {
                System.err.println("[NsdHelper] Error in cleanup: ${e.message}")
            }
        }
        resolveListeners.clear()
    }
}
