package com.example.pastillerointeligente.models;

import java.util.Locale;

public class Horario {

    private long id;
    private long usuarioId;
    private String medicamento;
    private int hora;
    private int minuto;
    private String dias;      // 7 caracteres: Lun, Mar, Mié, Jue, Vie, Sáb, Dom
    private int toma;         // 1 = compuerta 1, 2 = compuerta 2
    private boolean activo;
    private String firebaseId;   // id en Firebase (null si aún no se sube)

    public Horario(long id, long usuarioId, String medicamento,
                   int hora, int minuto, String dias, int toma, boolean activo) {
        this.id = id;
        this.usuarioId = usuarioId;
        this.medicamento = medicamento;
        this.hora = hora;
        this.minuto = minuto;
        this.dias = dias;
        this.toma = toma;
        this.activo = activo;
    }

    // Texto tipo "08:30"
    public String getHoraTexto() {
        return String.format(Locale.getDefault(), "%02d:%02d", hora, minuto);
    }

    // Texto tipo "Toma 1"
    public String getTomaTexto() {
        return "Toma " + toma;
    }

    // Texto tipo "Lun, Mié, Vie" o "Todos los días"
    public String getDiasTexto() {
        if ("1111111".equals(dias)) return "Todos los días";

        String[] nombres = {"Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom"};
        StringBuilder sb = new StringBuilder();

        for (int i = 0; i < 7 && i < dias.length(); i++) {
            if (dias.charAt(i) == '1') {
                if (sb.length() > 0) sb.append(", ");
                sb.append(nombres[i]);
            }
        }
        return sb.length() == 0 ? "Sin días" : sb.toString();
    }

    // indice: 0 = Lunes ... 6 = Domingo
    public boolean tomaElDia(int indice) {
        return indice >= 0 && indice < dias.length() && dias.charAt(indice) == '1';
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getUsuarioId() { return usuarioId; }
    public void setUsuarioId(long usuarioId) { this.usuarioId = usuarioId; }

    public String getMedicamento() { return medicamento; }
    public void setMedicamento(String medicamento) { this.medicamento = medicamento; }

    public int getHora() { return hora; }
    public void setHora(int hora) { this.hora = hora; }

    public int getMinuto() { return minuto; }
    public void setMinuto(int minuto) { this.minuto = minuto; }

    public String getDias() { return dias; }
    public void setDias(String dias) { this.dias = dias; }

    public int getToma() { return toma; }
    public void setToma(int toma) { this.toma = toma; }

    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public String getFirebaseId() { return firebaseId; }
    public void setFirebaseId(String firebaseId) { this.firebaseId = firebaseId; }
}