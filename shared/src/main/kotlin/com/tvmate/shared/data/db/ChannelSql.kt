package com.tvmate.shared.data.db

import androidx.sqlite.db.SimpleSQLiteQuery
import com.tvmate.shared.data.ChannelQuery

/** Builds the channel list SQL: any number of choices inside one filter, all filters combined. */
internal object ChannelSql {
    fun list(q: ChannelQuery): SimpleSQLiteQuery {
        val args = mutableListOf<Any>()
        val where = where(q, args)
        args += q.limit
        return SimpleSQLiteQuery(
            "SELECT * FROM channels WHERE $where " +
                "ORDER BY CASE WHEN name GLOB '[A-Za-z0-9]*' THEN 0 ELSE 1 END, name COLLATE NOCASE LIMIT ?",
            args.toTypedArray(),
        )
    }

    fun count(q: ChannelQuery): SimpleSQLiteQuery {
        val args = mutableListOf<Any>()
        val where = where(q, args)
        return SimpleSQLiteQuery("SELECT COUNT(*) FROM channels WHERE $where", args.toTypedArray())
    }

    private fun where(q: ChannelQuery, args: MutableList<Any>): String {
        val parts = mutableListOf("streamCount > 0", "id NOT IN (SELECT channelId FROM hidden_channels)")
        if (!q.filters.showNsfw) parts += "isNsfw = 0"
        if (!q.filters.showGeoBlocked) parts += "geoBlocked = 0"
        if (!q.filters.showNot247) parts += "not247 = 0"
        val text = q.text.trim()
        if (text.isNotEmpty()) {
            parts += "name LIKE '%' || ? || '%'"
            args += text
        }

        fun countryIn(values: Set<String>): String? {
            if (values.isEmpty()) return null
            args.addAll(values)
            return "IFNULL(country, '') IN (${values.joinToString(",") { "?" }})"
        }
        // categories and languages are comma separated columns
        fun listHas(column: String, values: Set<String>): String? {
            if (values.isEmpty()) return null
            args.addAll(values)
            return values.joinToString(" OR ", "(", ")") { "(',' || $column || ',') LIKE '%,' || ? || ',%'" }
        }

        val folder = q.folder
        if (folder == null) {
            countryIn(q.selection.countries)?.let { parts += it }
            listHas("categories", q.selection.categories)?.let { parts += it }
            listHas("languages", q.selection.languages)?.let { parts += it }
        } else {
            listHas("categories", folder.categories)?.let { parts += it }
            val audience = listOfNotNull(listHas("languages", folder.languages), countryIn(folder.countries))
            if (audience.isNotEmpty()) parts += audience.joinToString(" OR ", "(", ")")
        }
        return parts.joinToString(" AND ")
    }
}
