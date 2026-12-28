package modle_1.example.second.components

/**
 * Built-in validation modes supported by [ValidatedInputField].
 */
enum class ValidationType(internal val xmlValue: Int) {
    NONE(0),
    EMAIL(1),
    PHONE(2),
    PASSWORD(3),
    REQUIRED(4);

    companion object {
        /** Returns the validation type matching [value] from XML attributes, defaulting to [NONE]. */
        fun fromXmlValue(value: Int): ValidationType =
            entries.firstOrNull { it.xmlValue == value } ?: NONE
    }
}
