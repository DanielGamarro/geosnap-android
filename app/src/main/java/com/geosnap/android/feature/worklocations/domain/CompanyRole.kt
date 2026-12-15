package com.geosnap.android.feature.worklocations.domain

/**
 * [UBICACIONES - ROL DE EMPRESA] Espejo tipado de CompanyRole de geosnap-backend.
 *
 * Incluye UNKNOWN como respaldo defensivo: si el backend añade un rol nuevo en el futuro antes
 * de que el usuario actualice la app, evitamos excepciones al parsear la respuesta JSON.
 */
enum class CompanyRole(val displayName: String) {
    EMPLOYEE("Empleado"),
    SUPERVISOR("Supervisor"),
    COMPANY_ADMIN("Admin de empresa"),
    SYSTEM_ADMIN("Admin del sistema"),
    UNKNOWN("Rol desconocido");

    /** Indica si este rol puede acceder a vistas de supervisión/gestión de empresa (Fase 4). */
    val canViewCompanyAttendance: Boolean
        get() = this == SUPERVISOR || this == COMPANY_ADMIN || this == SYSTEM_ADMIN

    /** Indica si este rol puede crear sedes o dar de alta empleados en su empresa. */
    val canManageCompany: Boolean
        get() = this == COMPANY_ADMIN || this == SYSTEM_ADMIN

    companion object {
        fun fromApi(rawRole: String?): CompanyRole {
            return when (rawRole?.trim()?.uppercase()) {
                "EMPLOYEE" -> EMPLOYEE
                "SUPERVISOR" -> SUPERVISOR
                "COMPANY_ADMIN" -> COMPANY_ADMIN
                "SYSTEM_ADMIN" -> SYSTEM_ADMIN
                else -> UNKNOWN
            }
        }
    }
}
