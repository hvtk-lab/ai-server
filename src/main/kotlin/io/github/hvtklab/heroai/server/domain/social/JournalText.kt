package io.github.hvtklab.heroai.server.domain.social

import io.github.hvtklab.heroai.contract.common.i18n.LocalizedParam
import io.github.hvtklab.heroai.contract.common.i18n.LocalizedText

internal fun journalText(key: String, fallback: String, vararg params: Pair<String, LocalizedParam>) =
    LocalizedText("journal.$key", params.toMap(), fallback)
