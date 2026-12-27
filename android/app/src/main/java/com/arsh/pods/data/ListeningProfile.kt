package com.arsh.pods.data

import com.arsh.pods.bluetooth.AACPManager.Companion.ControlCommandIdentifiers as Command

/** Only store values actually available for this pair. */
internal data class ListeningProfile(
    val mode: Int?, val strength: Int?, val conversation: Int?, val eq: CustomEq?
) {
    val empty get() = mode == null && strength == null && conversation == null && eq == null
    fun encode() = listOf(mode, strength, conversation, eq?.state, eq?.low, eq?.mid, eq?.high)
        .joinToString(",") { it?.toString() ?: "-" }

    companion object {
        fun capture(values: Map<Command, ByteArray>, capabilities: Set<Capability>, eq: CustomEq?): ListeningProfile {
            fun read(id: Command, capability: Capability, range: IntRange) =
                values[id]?.firstOrNull()?.toInt()?.takeIf { capability in capabilities && it in range }
            return ListeningProfile(
                read(Command.LISTENING_MODE, Capability.LISTENING_MODE, 1..4),
                read(Command.AUTO_ANC_STRENGTH, Capability.ADAPTIVE_AUDIO, 0..100),
                read(Command.CONVERSATION_DETECT_CONFIG, Capability.CONVERSATION_AWARENESS, 1..2),
                eq?.takeIf { Capability.CUSTOM_EQ in capabilities }
            )
        }

        fun decode(text: String): ListeningProfile? = runCatching {
            val values = text.split(',').map { if (it == "-") null else it.toInt() }
            require(values.size == 7)
            val eq = values[3]?.let {
                require(it in 1..2)
                CustomEq(it, values[4]!!, values[5]!!, values[6]!!)
            }
            require(values[0] == null || values[0] in 1..4)
            require(values[1] == null || values[1] in 0..100)
            require(values[2] == null || values[2] in 1..2)
            ListeningProfile(values[0], values[1], values[2], eq).takeUnless { it.empty }
        }.getOrNull()
    }
}
