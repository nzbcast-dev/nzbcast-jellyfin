package nzbcast.lint

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtWhenEntry

/** Reports a `when` branch whose arrow is on a line below its last condition. */
class WhenArrowOnOwnLine(config: Config) : Rule(
    config,
    "A when branch keeps its arrow on the line of its last condition.",
) {
    override fun visitWhenEntry(entry: KtWhenEntry) {
        super.visitWhenEntry(entry)

        val arrow = entry.node.findChildByType(KtTokens.ARROW)?.psi ?: return
        val lineBeforeArrow = entry.text.take(arrow.startOffsetInParent).substringAfterLast('\n')
        if (lineBeforeArrow.isNotBlank()) return

        report(
            Finding(
                entity = Entity.from(arrow),
                message = "Move this arrow up to the line of the branch's last condition.",
            ),
        )
    }
}
