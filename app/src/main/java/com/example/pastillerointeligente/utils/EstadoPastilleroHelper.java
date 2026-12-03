package com.example.pastillerointeligente.utils;

// Textos y reglas comunes para mostrar el estado del pastillero
public class EstadoPastilleroHelper {

    // Si el ESP32 no avisa en 90 segundos, se considera sin comunicación
    public static final long LIMITE_CONEXION_MS = 90_000;

    private static final String[] POSICIONES = {
            "Posición inicial", "Lunes", "Martes", "Miércoles",
            "Jueves", "Viernes", "Sábado", "Domingo"
    };

    public static boolean estaConectado(Long ultimaConexion) {
        return ultimaConexion != null
                && System.currentTimeMillis() - ultimaConexion < LIMITE_CONEXION_MS;
    }

    public static String textoUltimaConexion(Long ultimaConexion) {
        if (ultimaConexion == null) return "Aún no se ha conectado";

        long minutos = (System.currentTimeMillis() - ultimaConexion) / 60000;
        if (minutos < 1) return "Conectado ahora";
        if (minutos < 60) return "Última conexión hace " + minutos + " min";

        long horas = minutos / 60;
        if (horas < 24) return "Última conexión hace " + horas + " h";
        return "Última conexión hace " + (horas / 24) + " días";
    }

    // 0 = posición inicial, 1 a 7 = Lunes a Domingo
    public static String textoPosicion(Long posicion) {
        if (posicion == null || posicion < 0 || posicion > 7) return "Posición desconocida";
        if (posicion == 0) return POSICIONES[0];
        return POSICIONES[posicion.intValue()] + " en posición";
    }
}