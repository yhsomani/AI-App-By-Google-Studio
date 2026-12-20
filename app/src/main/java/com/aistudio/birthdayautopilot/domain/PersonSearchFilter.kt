package com.aistudio.birthdayautopilot.domain

object PersonSearchFilter {
    private val PHONE_QUERY_CHARS = setOf(' ', '+', '-', '(', ')', '.')

    fun matches(
        person: Person,
        rawQuery: String,
        includeSecondaryFields: Boolean = true,
    ): Boolean {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return true

        if (person.name.lowercase().contains(query)) return true
        if (matchesPhone(person.phoneNumber, query)) return true

        if (includeSecondaryFields) {
            if (person.relationship.displayName.lowercase().contains(query)) return true
            if (person.importantFacts.any { it.lowercase().contains(query) }) return true
        }
        return false
    }

    fun matchesPhone(phoneNumber: String?, rawQuery: String): Boolean {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return false
        val phone = phoneNumber?.trim()?.takeIf { it.isNotEmpty() } ?: return false

        if (phone.lowercase().contains(query)) return true

        if (query.all { it.isDigit() || it in PHONE_QUERY_CHARS }) {
            val queryDigits = query.filter { it.isDigit() }
            if (queryDigits.isNotEmpty()) {
                val phoneDigits = phone.filter { it.isDigit() }
                if (phoneDigits.contains(queryDigits)) return true
            }
        }
        return false
    }

    fun filterPeople(
        people: List<Person>,
        rawQuery: String,
        relationship: RelationshipCategory? = null,
        month: Int? = null,
        includeSecondaryFields: Boolean = true,
    ): List<Person> = people.filter { person ->
        matches(person, rawQuery, includeSecondaryFields) &&
            (relationship == null || person.relationship == relationship) &&
            (month == null || person.birthdayMonth == month)
    }
}
