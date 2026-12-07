package io.github.krosstack.kscope.context.token

import io.github.krosstack.kscope.context.TokenCountKey
import io.github.krosstack.kscope.context.TokenCountStore
import io.github.krosstack.kscope.model.context.TokenCount
import io.github.krosstack.kscope.model.context.TokenizerId
import io.github.krosstack.kscope.spi.context.TokenEstimator
import kotlin.test.Test
import kotlin.test.assertEquals

internal class PackageTokensTest {
    @Test
    fun `a text with an isolated surrogate is never answered from the count of its replacement`() {
        val remembered = mutableMapOf<TokenCountKey, TokenCount>()
        val store = object : TokenCountStore {
            override fun recall(key: TokenCountKey) = remembered[key]
            override fun remember(key: TokenCountKey, count: TokenCount) {
                remembered[key] = count
            }
        }
        val estimator = object : TokenEstimator {
            override val id = TokenizerId("test")
            override fun count(text: String) = TokenCount(text.length + text.count { it == '\uD800' } * 1000)
            override fun truncate(text: String, maxTokens: TokenCount) = text
        }
        val tokens = PackageTokens(estimator, store)
        val plain = "?".repeat(LONG)
        val malformed = "?".repeat(LONG - 1) + "\uD800"

        val first = tokens.count(plain)
        val second = tokens.count(malformed)

        assertEquals(TokenCount(LONG), first)
        assertEquals(estimator.count(malformed), second)
    }

    private companion object {
        const val LONG = 5_000
    }
}
