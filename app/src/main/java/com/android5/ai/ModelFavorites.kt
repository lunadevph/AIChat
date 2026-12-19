package com.android5.ai

/** Length-prefix the provider so identical model IDs remain independent. */
internal object ModelFavorites {
    fun key(provider: String, model: String): String = "${provider.length}:$provider$model"

    fun toggle(favorites: Set<String>, provider: String, model: String): Set<String> {
        val key = key(provider, model)
        return if (key in favorites) favorites - key else favorites + key
    }
}
