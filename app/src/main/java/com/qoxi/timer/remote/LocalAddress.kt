// SPDX-License-Identifier: GPL-2.0-or-later

package com.qoxi.timer.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.SocketException

/**
 * The tablet's address on the local network (e.g. 192.168.1.23), or null without one.
 * Prefers Wi-Fi interfaces, so it also works on a phone's hotspot that has no internet.
 */
fun localIpv4Address(): String? {
    val interfaces = try {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
    } catch (_: SocketException) {
        return null
    }
    return interfaces
        .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
        .sortedByDescending { it.name.startsWith("wlan") || it.name.startsWith("eth") }
        .flatMap { it.inetAddresses.toList() }
        .filterIsInstance<Inet4Address>()
        .firstOrNull { it.isSiteLocalAddress }
        ?.hostAddress
}

/** [localIpv4Address], checked every few seconds so it follows Wi-Fi changes. */
fun localAddressUpdates(intervalMs: Long = 3_000): Flow<String?> = flow {
    while (true) {
        emit(localIpv4Address())
        delay(intervalMs)
    }
}.distinctUntilChanged().flowOn(Dispatchers.IO)
