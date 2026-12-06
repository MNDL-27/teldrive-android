package io.github.mndl27.teldrive.core.network

import java.net.Inet6Address
import java.net.InetAddress
import java.net.UnknownHostException

object HostClassifier {
    private val localSuffixes = listOf(".local", ".lan", ".home.arpa", ".internal")
    private val ipv6Characters = Regex("[0-9a-fA-F:.]+")

    fun isLocalHost(host: String): Boolean {
        val name = host.removeSurrounding("[", "]").removeSuffix(".").lowercase()
        if (':' in name) {
            val address = ipv6(name) ?: return false
            val first = address.address[0].toInt() and 255
            val second = address.address[1].toInt() and 255
            return address.isLoopbackAddress ||
                first and 254 == 252 ||
                (first == 254 && second and 192 == 128)
        }
        if (localSuffixes.any(name::endsWith)) return true
        val parts = name.split('.')
        if (parts.size == 1) {
            val legacyHexAddress =
                name.startsWith("0x") && name.drop(2).all { it in '0'..'9' || it in 'a'..'f' }
            return !legacyHexAddress && name.any { it in 'a'..'z' }
        }
        if (parts.size != 4) return false
        val octets = parts.map { part ->
            val octet = part.toIntOrNull() ?: return false
            if (octet !in 0..255 || octet.toString() != part) return false
            octet
        }
        return when (octets[0]) {
            10,
            127 -> true
            100 -> octets[1] in 64..127
            172 -> octets[1] in 16..31
            192 -> octets[1] == 168
            else -> false
        }
    }

    internal fun ipv6(host: String): Inet6Address? {
        if (':' !in host || !host.matches(ipv6Characters)) return null
        return try {
            InetAddress.getByName(host) as? Inet6Address
        } catch (_: UnknownHostException) {
            null
        }
    }
}
