package com.example.rutautpnative.model

import com.example.rutautpnative.ui.idioma.L
import com.example.rutautpnative.ui.theme.TematicaEmpresa

//----Identidad de muestra (CuentaPerfil.swift de iOS fc8563a)----
// La app la utiliza hasta integrar el inicio de sesión UTP. Perfil, Datos
// personales y el carné comparten esta única fuente.
data class CuentaPerfil(val nombre: String, val correoUTP: String) {
    val iniciales: String
        get() = nombre.split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2).map { it.first() }.joinToString("")

    companion object {
        val muestra = CuentaPerfil(nombre = "Joaquín Díaz", correoUTP = "joaquin.diaz@utp.edu.pe")
    }
}

/// «Estudiante UTP», «Comunidad escolar · Innova Schools» o «Colaborador · Interbank».
val TematicaEmpresa.afiliacionPerfil: String
    get() = when (this) {
        TematicaEmpresa.UTP -> L.t("Estudiante UTP", "UTP student")
        TematicaEmpresa.INNOVA_SCHOOLS -> L.f("Comunidad escolar · {0}", "School community · {0}", nombre)
        else -> L.f("Colaborador · {0}", "Employee · {0}", nombre)
    }
