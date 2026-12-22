package com.adanharem.restaurante.model;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Catálogo de roles del sistema.
 *
 * <p>Se mantiene como constantes de texto (y no como enum) porque el rol viaja
 * como String en la columna {@code usuarios.role} y en las expresiones de
 * seguridad, pero centralizarlo aquí evita erratas dispersas por el código.
 */
public final class Rol {

    public static final String ADMIN = "ADMIN";
    public static final String MESERO = "MESERO";
    public static final String COCINERO = "COCINERO";
    public static final String CAJERO = "CAJERO";
    public static final String USER = "USER";

    /** Roles con acceso a la zona de administración. */
    private static final String[] STAFF_ROLES = { ADMIN, MESERO, COCINERO, CAJERO };

    /** Roles que un administrador puede asignar al dar de alta a un empleado. */
    private static final Set<String> ASIGNABLES = Set.of(ADMIN, MESERO, COCINERO, CAJERO);

    private Rol() {
    }

    /** Copia defensiva para las expresiones {@code hasAnyRole(...)}. */
    public static String[] staff() {
        return STAFF_ROLES.clone();
    }

    /** Conjunto ordenado para poblar el {@code <select>} del alta de empleados. */
    public static Set<String> asignables() {
        return new LinkedHashSet<>(java.util.List.of(MESERO, COCINERO, CAJERO, ADMIN));
    }

    /**
     * Valida el rol recibido en un formulario. Impide que alguien manipule el
     * POST para auto-asignarse un rol inexistente o privilegiado.
     */
    public static boolean esAsignable(String rol) {
        return rol != null && ASIGNABLES.contains(rol);
    }
}
