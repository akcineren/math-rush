package com.mathrush.app

object Config {
    // DigitalOcean Droplet IP
    const val WS_URL_PRODUCTION = "ws://164.92.202.2:8080/"

    // For Android Emulator (if testing locally)
    const val WS_URL_EMULATOR = "ws://10.0.2.2:8080/"

    // For Physical Android Device (if testing locally on same WiFi)
    // Replace with your computer's actual IP address
    const val WS_URL_DEVICE = "ws://192.168.1.10:8080/"

    /**
     * Get WebSocket URL - defaults to DigitalOcean production server
     * 
     * For local testing: change to return WS_URL_EMULATOR
     * For production: uses DigitalOcean server
     */
    fun getWebSocketUrl(): String {
        // Production: Use DigitalOcean server
        return WS_URL_PRODUCTION
        
        // For local testing, uncomment below:
        // return WS_URL_EMULATOR
        
        // For physical device on same WiFi, update WS_URL_DEVICE with your computer's IP:
        // return if (isRunningOnEmulator()) {
        //     WS_URL_EMULATOR
        // } else {
        //     WS_URL_DEVICE
        // }
    }

    /**
     * Detects if the app is running on an Android emulator
     */
    private fun isRunningOnEmulator(): Boolean {
        return android.os.Build.FINGERPRINT.contains("generic")
                || android.os.Build.FINGERPRINT.contains("unknown")
                || android.os.Build.MODEL.contains("google_sdk")
                || android.os.Build.MODEL.contains("Emulator")
                || android.os.Build.MODEL.contains("Android SDK built for x86")
                || android.os.Build.MANUFACTURER.contains("Genymotion")
                || (android.os.Build.BRAND.startsWith("generic") && android.os.Build.DEVICE.startsWith("generic"))
                || "google_sdk" == android.os.Build.PRODUCT
    }
}
