package com.xiaoya.growth.engine.packaging

/** 安装状态机（对齐 DDL package_installations.status，勘误 6.5 无 UPDATING）。 */
enum class InstallStatus {
    IMPORTING, DOWNLOADING, VALIDATING, INSTALLING, INSTALLED, FAILED, ROLLED_BACK, UNINSTALLED;

    companion object {
        private val transitions: Map<InstallStatus, Set<InstallStatus>> = mapOf(
            IMPORTING to setOf(VALIDATING, FAILED),
            DOWNLOADING to setOf(VALIDATING, FAILED),
            VALIDATING to setOf(INSTALLING, FAILED),
            INSTALLING to setOf(INSTALLED, FAILED, ROLLED_BACK),
            INSTALLED to setOf(UNINSTALLED, ROLLED_BACK),
            FAILED to setOf(IMPORTING, DOWNLOADING, UNINSTALLED),
            ROLLED_BACK to setOf(UNINSTALLED),
            UNINSTALLED to emptySet(),
        )

        fun canTransition(from: InstallStatus, to: InstallStatus): Boolean =
            transitions[from]?.contains(to) == true
    }
}