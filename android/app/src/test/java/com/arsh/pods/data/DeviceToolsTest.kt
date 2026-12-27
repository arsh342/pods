package com.arsh.pods.data

import com.arsh.pods.bluetooth.AACPManager.Companion.ControlCommandIdentifiers as Command
import com.arsh.pods.presentation.widgets.listeningModes
import com.arsh.pods.utils.*
import org.junit.Assert.*
import org.junit.Test

class DeviceToolsTest {
    @Test fun modesRespectModelAndOffPreference() {
        val basic = setOf(Capability.LISTENING_MODE)
        assertTrue(listeningModes(emptySet(), true).isEmpty())
        assertEquals(listOf(3, 2), listeningModes(basic, false))
        assertEquals(listOf(1, 3, 4, 2), listeningModes(basic + Capability.ADAPTIVE_AUDIO, true))
    }

    @Test fun alertEditorValidatesAndNormalizes() {
        assertEquals(listOf(2, 20), parseAlerts("20, 2,20"))
        assertEquals(emptyList<Int>(), parseAlerts(" "))
        for (input in listOf("0", "96", "20,", "5,a", "1,2,3,4,5,6,7,8,9")) assertNull(parseAlerts(input))
    }

    @Test fun customThresholdsRearmOnlyAfterRecharge() {
        val levels = listOf(25, 5)
        assertEquals(25, nextBatteryAlert(19, false, null, levels).notify)
        assertNull(nextBatteryAlert(23, false, 25, levels).notify)
        assertEquals(5, nextBatteryAlert(3, false, 25, levels).notify)
        assertEquals(5, nextBatteryAlert(29, true, 5, levels).lowestSent)
        assertNull(nextBatteryAlert(30, true, 5, levels).lowestSent)
        assertNull(nextBatteryAlert(2, false, null, emptyList()).notify)
    }

    @Test fun caseAlertIsIndependentOfEarbuds() {
        val readings = listOf(Battery(BatteryComponent.CASE, 24, 2), Battery(BatteryComponent.LEFT, 8, 2))
        assertEquals(listOf(readings.first()), lowBatteryParts(readings) { if (it == BatteryComponent.CASE) 25 else 5 })
    }

    @Test fun historyOnlyRecordsRealChanges() {
        val b = Battery(BatteryComponent.CASE, 40, BatteryStatus.NOT_CHARGING)
        val history = appendReadings(emptyList(), listOf(b), 1)
        assertSame(history, appendReadings(history, listOf(b), 2))
        assertSame(history, appendReadings(history, listOf(b.copy(status = BatteryStatus.DISCONNECTED)), 3))
        val charging = appendReadings(history, listOf(b.copy(status = BatteryStatus.CHARGING)), 4)
        assertEquals(2, charging.size)
        assertEquals(charging.first(), BatterySample.decode(charging.first().encode()))
        assertEquals(4L, charging.first().time)
    }

    @Test fun journalIsBounded() {
        val history = (1..300).fold(emptyList<BatterySample>()) { entries, n ->
            appendReadings(entries, listOf(Battery(4, n % 100 + 1, 2)), n.toLong())
        }
        assertEquals(240, history.size)
        assertEquals(300L, history.first().time)
    }

    @Test fun profileRestoresReportedControlsOnly() {
        val eq = CustomEq(2, 30, 50, 66)
        val values = mapOf(Command.LISTENING_MODE to byteArrayOf(4),
            Command.CONVERSATION_DETECT_CONFIG to byteArrayOf(1),
            Command.AUTO_ANC_STRENGTH to byteArrayOf(0))
        val profile = ListeningProfile.capture(values, Capability.entries.toSet(), eq)
        assertEquals(ListeningProfile(4, 0, 1, eq), ListeningProfile.decode(profile.encode()))
        assertEquals(ListeningProfile(4, null, null, null),
            ListeningProfile.capture(values, setOf(Capability.LISTENING_MODE), eq))
        assertTrue(ListeningProfile.capture(emptyMap(), emptySet(), null).empty)
    }

    @Test fun invalidProfileCannotSendCommands() {
        assertNull(ListeningProfile.decode("5,20,1,-,-,-,-"))
        assertNull(ListeningProfile.decode("4,20,1,2,101,25,30"))
        assertNull(ListeningProfile.decode("invalid"))
    }
}
