package com.xiaoya.growth.core.database

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 执行 SQL 脚本。识别 CREATE TRIGGER ... BEGIN ... END; 块（块内分号不切分），
 * 跳过 PRAGMA 与整行注释。statementFilter 可按语句首关键字筛选（如仅执行触发器）。
 */
object SqlScriptExecutor {

    fun execute(
        db: SupportSQLiteDatabase,
        script: String,
        statementFilter: (String) -> Boolean = { true },
    ) {
        val buffer = StringBuilder()
        var inTrigger = false
        for (rawLine in script.lineSequence()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith("--")) continue
            if (line.startsWith("PRAGMA", ignoreCase = true)) continue
            buffer.append(rawLine).append('\n')
            val upper = line.uppercase()
            if (!inTrigger && upper.startsWith("CREATE TRIGGER")) inTrigger = true
            val statementEnd = if (inTrigger) upper == "END;" else line.endsWith(";")
            if (statementEnd) {
                val sql = buffer.toString().trim()
                if (sql.isNotEmpty() && statementFilter(sql)) db.execSQL(sql)
                buffer.setLength(0)
                inTrigger = false
            }
        }
        val tail = buffer.toString().trim()
        if (tail.isNotEmpty() && statementFilter(tail)) db.execSQL(tail)
    }
}