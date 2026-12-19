package dev.versatia.rpg.shops.items

/**
 * The parameters of an item of VersatiaRpg-Items as its type makes it: a required parameter that is left out takes its
 * default from `parameter-defaults` of config.yml, and an item stores only the parameters its type has. Pure functions,
 * so that the rule is tested without the server.
 */
internal object ItemParameters {
    /** What an item of a type with the [allowed] parameters stores when made with [given]: the [defaults] of its [required] ones fill the gaps. */
    fun stored(
        required: Collection<String>,
        allowed: Collection<String>,
        defaults: Map<String, String>,
        given: Map<String, String>,
    ): Map<String, String> = (defaults.filterKeys { it in required } + given).filterKeys { it in allowed }

    /** The required parameters that neither [given] nor a default gives, so an item cannot be made without them. */
    fun missing(required: Collection<String>, given: Map<String, String>, defaults: Map<String, String>): Set<String> =
        required.toSet() - given.keys - defaults.keys
}
