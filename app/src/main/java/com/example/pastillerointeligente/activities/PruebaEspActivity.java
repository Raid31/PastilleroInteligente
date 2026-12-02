package com.example.pastillerointeligente.activities;

import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.SesionManager;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.SocketTimeoutException;
import java.net.URL;
import java.net.URLEncoder;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.example.pastillerointeligente.utils.DesarrolladorHelper;

public class PruebaEspActivity extends AppCompatActivity {

    // Tipos de petición, para interpretar bien cada respuesta
    private static final int TIPO_PING = 0;
    private static final int TIPO_HORARIO = 1;
    private static final int TIPO_ESTADO = 2;
    private static final int TIPO_BORRAR = 3;

    private EditText etIp;
    private Button btnProbar, btnEnviarHorario, btnUnMinuto, btnEstado, btnBorrar;
    private TextView tvRespuesta;

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;
    private SharedPreferences prefs;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_prueba_esp);
        DesarrolladorHelper.verificar(esDev -> {
            if (!esDev) {
                Toast.makeText(this, "Solo para desarrolladores", Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);
        prefs = getSharedPreferences("config_pastillero", MODE_PRIVATE);

        etIp = findViewById(R.id.etIp);
        btnProbar = findViewById(R.id.btnProbar);
        btnEnviarHorario = findViewById(R.id.btnEnviarHorario);
        btnUnMinuto = findViewById(R.id.btnUnMinuto);
        btnEstado = findViewById(R.id.btnEstado);
        btnBorrar = findViewById(R.id.btnBorrar);
        tvRespuesta = findViewById(R.id.tvRespuesta);

        etIp.setText(prefs.getString("ip_esp", ""));

        btnProbar.setOnClickListener(v -> enviar("/ping", TIPO_PING));
        btnEnviarHorario.setOnClickListener(v -> enviarPrimerHorario());
        btnUnMinuto.setOnClickListener(v -> enviarHorarioEnUnMinuto());
        btnEstado.setOnClickListener(v -> enviar("/estado", TIPO_ESTADO));
        btnBorrar.setOnClickListener(v -> enviar("/borrar", TIPO_BORRAR));
    }

    // ===================== Envío de horarios =====================

    private void enviarPrimerHorario() {
        List<Horario> lista = dbHelper.obtenerHorarios(sesion.getUsuarioId());

        if (lista.isEmpty()) {
            Toast.makeText(this, "No tienes horarios guardados en la app", Toast.LENGTH_SHORT).show();
            return;
        }

        Horario h = lista.get(0);
        enviarHorario(h.getMedicamento(), h.getHora(), h.getMinuto(), h.getDias());
    }

    private void enviarHorarioEnUnMinuto() {
        Calendar enUnMinuto = Calendar.getInstance();
        enUnMinuto.add(Calendar.MINUTE, 1);

        int hora = enUnMinuto.get(Calendar.HOUR_OF_DAY);
        int minuto = enUnMinuto.get(Calendar.MINUTE);

        // Usa el nombre del primer medicamento guardado, o uno de prueba
        String medicamento = "Pastilla de prueba";
        List<Horario> lista = dbHelper.obtenerHorarios(sesion.getUsuarioId());
        if (!lista.isEmpty()) {
            medicamento = lista.get(0).getMedicamento();
        }

        enviarHorario(medicamento, hora, minuto, "1111111");
    }

    private void enviarHorario(String medicamento, int hora, int minuto, String dias) {
        try {
            String ruta = "/horario"
                    + "?medicamento=" + URLEncoder.encode(medicamento, "UTF-8")
                    + "&hora=" + hora
                    + "&minuto=" + minuto
                    + "&dias=" + dias;
            enviar(ruta, TIPO_HORARIO);
        } catch (Exception e) {
            tvRespuesta.setText("Error al preparar el horario: " + e.getMessage());
        }
    }

    // ===================== Comunicación con el ESP32 =====================

    private void enviar(String ruta, int tipo) {
        String ip = etIp.getText().toString().trim();

        if (ip.isEmpty()) {
            Toast.makeText(this, "Escribe la IP del pastillero", Toast.LENGTH_SHORT).show();
            return;
        }

        prefs.edit().putString("ip_esp", ip).apply();
        tvRespuesta.setText("Enviando a " + ip + " ...");
        activarBotones(false);

        executor.execute(() -> {
            String resultado;
            HttpURLConnection conexion = null;

            try {
                URL url = new URL("http://" + ip + ruta);
                conexion = (HttpURLConnection) url.openConnection();
                conexion.setRequestMethod("GET");
                conexion.setConnectTimeout(5000);
                conexion.setReadTimeout(5000);

                int codigo = conexion.getResponseCode();
                InputStream entrada = (codigo >= 400)
                        ? conexion.getErrorStream()
                        : conexion.getInputStream();

                String cuerpo = leer(entrada);
                resultado = interpretar(cuerpo, codigo, tipo);

            } catch (SocketTimeoutException e) {
                resultado = "❌ No respondió a tiempo.\n¿El ESP32 está encendido y en la misma red?";
            } catch (Exception e) {
                resultado = "❌ No se pudo conectar.\n" + e.getMessage();
            } finally {
                if (conexion != null) conexion.disconnect();
            }

            String mensajeFinal = resultado;
            handler.post(() -> {
                tvRespuesta.setText(mensajeFinal);
                activarBotones(true);
            });
        });
    }

    private String leer(InputStream entrada) throws Exception {
        if (entrada == null) return "";
        BufferedReader lector = new BufferedReader(new InputStreamReader(entrada, "UTF-8"));
        StringBuilder sb = new StringBuilder();
        String linea;
        while ((linea = lector.readLine()) != null) {
            sb.append(linea);
        }
        lector.close();
        return sb.toString();
    }

    private String interpretar(String cuerpo, int codigo, int tipo) {
        try {
            JSONObject json = new JSONObject(cuerpo);

            switch (tipo) {
                case TIPO_PING:
                    return "✅ " + json.optString("mensaje", "Conectado");

                case TIPO_HORARIO:
                    if (json.optBoolean("recibido", false)) {
                        return "✅ El pastillero confirmó que recibió:\n"
                                + json.optString("medicamento") + " a las " + json.optString("hora")
                                + "\n\nHorarios guardados en el pastillero: " + json.optInt("guardados");
                    }
                    return "⚠️ El pastillero rechazó el horario: " + json.optString("error", cuerpo);

                case TIPO_ESTADO:
                    String evento = json.optString("ultimoEvento");
                    String horaEvento = json.optString("ultimoEventoHora");
                    return String.format(Locale.getDefault(),
                            "🕒 Hora del pastillero: %s\n💊 Horarios guardados: %d\n🔔 Alerta activa: %s\n\n📋 Último evento:\n%s%s",
                            json.optString("horaActual"),
                            json.optInt("horarios"),
                            json.optBoolean("alertaActiva") ? "SÍ, esperando el botón" : "no",
                            evento,
                            horaEvento.isEmpty() ? "" : " (" + horaEvento + ")");

                case TIPO_BORRAR:
                    return "🗑️ Se borraron los horarios del pastillero";

                default:
                    return cuerpo;
            }
        } catch (Exception e) {
            return "Respuesta (" + codigo + "): " + cuerpo;
        }
    }

    private void activarBotones(boolean activos) {
        btnProbar.setEnabled(activos);
        btnEnviarHorario.setEnabled(activos);
        btnUnMinuto.setEnabled(activos);
        btnEstado.setEnabled(activos);
        btnBorrar.setEnabled(activos);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}