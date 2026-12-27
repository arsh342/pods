package com.arsh.pods.data

import com.arsh.pods.bluetooth.AACPManager
import com.arsh.pods.bluetooth.AACPManager.Companion.ControlCommandIdentifiers
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ControlStateTest {
    @Test
    fun changedValuesReplaceOldStateBeforeListenersReadIt() {
        val manager = AACPManager()
        val repo = ControlCommandRepository(manager)
        val id = ControlCommandIdentifiers.IN_CASE_TONE_CONFIG
        val observed = mutableListOf<Byte>()
        repo.observe(id) { observed.add(repo.getValue(id)!!.first()) }
        manager.setControlCommandStatusValue(id, byteArrayOf(1))
        manager.setControlCommandStatusValue(id, byteArrayOf(2))
        assertEquals(listOf<Byte>(1, 2), observed)
        assertEquals(1, manager.controlCommandStatusList.size)
        assertArrayEquals(byteArrayOf(2), repo.getValue(id))
    }

    @Test
    fun preservesBothChimeVolumeBytes() {
        val manager = AACPManager()
        val id = ControlCommandIdentifiers.CHIME_VOLUME
        val volume = byteArrayOf(0x4A, 0x50)
        val packet = manager.createControlCommandPacket(id.value, volume)
        assertArrayEquals(volume, AACPManager.ControlCommand.fromByteArray(packet).value)
    }
}
