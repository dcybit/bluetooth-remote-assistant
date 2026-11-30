package com.bluetooth.carremote.bluetooth

import com.bluetooth.carremote.data.ConnectionState

interface Transport {
    fun connect(address: String)
    fun disconnect()
    fun write(data: ByteArray): Boolean
    fun close()
}

interface TransportCallback {
    fun onState(state: ConnectionState, msg: String? = null)
    fun onData(data: ByteArray)
}
