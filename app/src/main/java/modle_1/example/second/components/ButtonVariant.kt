package modle_1.example.second.components

/**
 * Visual style variants supported by [StylizedButton].
 */
enum class ButtonVariant(internal val xmlValue: Int) {
    FILLED(0),
    OUTLINE(1);

    companion object {
        /** Returns the variant matching [value] from XML attributes, defaulting to [FILLED]. */
        fun fromXmlValue(value: Int): ButtonVariant =
            entries.firstOrNull { it.xmlValue == value } ?: FILLED
    }
}
