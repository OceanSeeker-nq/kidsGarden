package com.xiaoya.growth.core.database

import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 执行 SQL 脚本（建库 DDL / 初始化）。
 * - 识别 CREATE TRIGGER ... BEGIN ... END; 块，块内分号不切分语句；
 * - 跳过 PRAGMA（foreign_keys 由 Room 在 onOpen 时启用）与整行注释。
 */
object SqlScriptExecutor {

    fun execute(db: SupportSQLiteDatabase, script: String) {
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
                if (sql.isNotEmpty()) db.execSQL(sql)
                buffer.setLength(0)
                inTrigger = false
            }
        }
        val tail = buffer.toString().trim()
        if (tail.isNotEmpty()) db.execSQL(tail)
    }
}