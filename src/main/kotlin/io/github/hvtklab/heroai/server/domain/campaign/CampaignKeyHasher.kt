package io.github.hvtklab.heroai.server.domain.campaign

import io.github.hvtklab.heroai.contract.common.CampaignRef
import io.github.hvtklab.heroai.contract.common.id.CampaignKey
import java.security.MessageDigest

object CampaignKeyHasher {
    fun hash(campaign: CampaignRef): CampaignKey {
        val raw = buildString {
            append(campaign.playerId.value)
            append('|')
            append(campaign.scenarioId.value)
            append('|')
            append(campaign.playerName)
            append('|')
            append(campaign.birthYear)
            append('|')
            append(campaign.branchId.orEmpty())
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString(separator = "") { byte ->
            ((byte.toInt() and 0xff) + 0x100).toString(16).substring(1)
        }
        return CampaignKey(hex)
    }
}
