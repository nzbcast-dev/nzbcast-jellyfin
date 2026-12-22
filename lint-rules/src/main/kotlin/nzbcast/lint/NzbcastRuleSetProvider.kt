package nzbcast.lint

import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

/** This repo's own detekt rules, configured under `nzbcast` in detekt.yml. */
class NzbcastRuleSetProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("nzbcast")

    override fun instance() = RuleSet(
        ruleSetId,
        listOf(::WhenArrowOnOwnLine),
    )
}
