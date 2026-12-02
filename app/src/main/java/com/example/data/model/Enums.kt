package com.example.data.model

enum class ContentSectionType(val label: String, val pluralLabel: String) {
    INFO("Info", "Info & Announcements"),
    NOTES("Notes", "Notes Library"),
    ASSIGNMENT("Assignment", "Assignments"),
    PAPERS("Papers", "Past Papers"),
    BOOKS("Books", "Book Library");

    companion object {
        fun fromRaw(raw: String?): ContentSectionType =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: INFO
    }
}

enum class MemberStatus(val label: String) {
    PENDING("Pending"),
    ACTIVE("Active"),
    SUSPENDED("Suspended");

    companion object {
        fun fromRaw(raw: String?): MemberStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}
