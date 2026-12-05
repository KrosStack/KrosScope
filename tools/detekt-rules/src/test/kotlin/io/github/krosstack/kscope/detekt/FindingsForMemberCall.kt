package io.github.krosstack.kscope.detekt

import dev.detekt.api.Finding

internal fun findingsForMemberCall(member: String, call: String, helper: String, setup: String = ""): List<Finding> =
    findingsIn(
        """
        class Alpha {
            $member
            fun first() { $setup; $call }
        }

        class Beta {
            $member
            fun first() { $setup; $call }
        }

        private $helper
        """,
    )
