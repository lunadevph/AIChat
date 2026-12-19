package com.android5.ai

import org.junit.Assert.*
import org.junit.Test

class ModelFavoritesTest {
    @Test fun sameModelIdAcrossProvidersIsIndependent() {
        val first = ModelFavorites.toggle(emptySet(), "A", "model")
        val both = ModelFavorites.toggle(first, "B", "model")
        assertEquals(2, both.size)
        assertEquals(setOf(ModelFavorites.key("B", "model")), ModelFavorites.toggle(both, "A", "model"))
    }

    @Test fun providerBoundaryCannotCollide() {
        assertNotEquals(ModelFavorites.key("ab", "c"), ModelFavorites.key("a", "bc"))
    }
}
