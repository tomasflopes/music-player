package dev.tomasflopes.musicplayer.core.search

interface SearchMatcher {
    val field: SearchField

    fun match(
        queryVariants: Set<String>,
        value: String,
    ): MatchTier?
}

class FieldMatcher(
    override val field: SearchField,
) : SearchMatcher {
    override fun match(
        queryVariants: Set<String>,
        value: String,
    ): MatchTier? {
        val valueVariants = TextNormalizer.variants(value)
        var best: MatchTier? = null
        for (query in queryVariants) {
            for (variant in valueVariants) {
                val tier = tier(query, variant) ?: continue
                if (best == null || tier.rank > best.rank) best = tier
            }
        }
        return best
    }

    private fun tier(
        query: String,
        value: String,
    ): MatchTier? =
        when {
            value == query -> MatchTier.EXACT
            value.startsWith(query) || value.contains(" $query") -> MatchTier.STARTS_WITH
            value.contains(query) -> MatchTier.CONTAINS
            else -> null
        }

    companion object {
        fun defaults(): Set<SearchMatcher> = SearchField.entries.map(::FieldMatcher).toSet()
    }
}
