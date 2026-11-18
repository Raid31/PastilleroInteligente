package com.example.pastillerointeligente.activities;

import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;
import com.example.pastillerointeligente.utils.AlarmaHelper;

import androidx.appcompat.app.AppCompatActivity;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.db.PastilleroDbHelper;
import com.example.pastillerointeligente.models.Horario;
import com.example.pastillerointeligente.utils.SesionManager;

import java.util.Locale;

public class CrearHorarioActivity extends AppCompatActivity {

    private TextView tvTituloPantalla, tvHoraSeleccionada;
    private EditText etMedicamento;
    private RadioGroup rgMomento;
    private RadioButton rbManana, rbTarde, rbNoche;
    private Button btnElegirHora, btnGuardar;
    private CheckBox cbTodos;
    private CheckBox[] cbDias; // 0 = Lunes ... 6 = Domingo

    private PastilleroDbHelper dbHelper;
    private SesionManager sesion;

    private int horaElegida = 8;
    private int minutoElegido = 0;
    private long horarioId = -1;          // -1 = horario nuevo
    private boolean activoOriginal = true;
    private boolean actualizandoChecks = false; // evita que los CheckBox se activen en cadena

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_crear_horario);

        dbHelper = new PastilleroDbHelper(this);
        sesion = new SesionManager(this);

        tvTituloPantalla = findViewById(R.id.tvTituloPantalla);
        tvHoraSeleccionada = findViewById(R.id.tvHoraSeleccionada);
        etMedicamento = findViewById(R.id.etMedicamento);
        rgMomento = findViewById(R.id.rgMomento);
        rbManana = findViewById(R.id.rbManana);
        rbTarde = findViewById(R.id.rbTarde);
        rbNoche = findViewById(R.id.rbNoche);
        btnElegirHora = findViewById(R.id.btnElegirHora);
        btnGuardar = findViewById(R.id.btnGuardar);
        cbTodos = findViewById(R.id.cbTodos);

        cbDias = new CheckBox[]{
                findViewById(R.id.cbLunes),
                findViewById(R.id.cbMartes),
                findViewById(R.id.cbMiercoles),
                findViewById(R.id.cbJueves),
                findViewById(R.id.cbViernes),
                findViewById(R.id.cbSabado),
                findViewById(R.id.cbDomingo)
        };

        configurarListeners();

        horarioId = getIntent().getLongExtra("HORARIO_ID", -1);

        if (horarioId == -1) {
            // Valores por defecto para un horario nuevo
            rbManana.setChecked(true);   // esto deja la hora en 08:00
            cbTodos.setChecked(true);    // esto marca los 7 días
        } else {
            cargarHorario();
        }
    }

    private void configurarListeners() {
        // Al elegir el momento del día se sugiere una hora
        rgMomento.setOnCheckedChangeListener((group, checkedId) -> {
            if (checkedId == R.id.rbManana) {
                setHora(8, 0);
            } else if (checkedId == R.id.rbTarde) {
                setHora(14, 0);
            } else if (checkedId == R.id.rbNoche) {
                setHora(20, 0);
            }
        });

        btnElegirHora.setOnClickListener(v ->
                new TimePickerDialog(
                        this,
                        (view, hora, minuto) -> setHora(hora, minuto),
                        horaElegida,
                        minutoElegido,
                        true // formato 24 horas
                ).show());

        // "Todos los días" marca o desmarca los 7
        cbTodos.setOnCheckedChangeListener((boton, marcado) -> {
            if (actualizandoChecks) return;
            actualizandoChecks = true;
            for (CheckBox cb : cbDias) {
                cb.setChecked(marcado);
            }
            actualizandoChecks = false;
        });

        // Si se marcan los 7 a mano, "Todos los días" se marca solo
        for (CheckBox cb : cbDias) {
            cb.setOnCheckedChangeListener((boton, marcado) -> {
                if (actualizandoChecks) return;
                actualizandoChecks = true;
                cbTodos.setChecked(todosLosDiasMarcados());
                actualizandoChecks = false;
            });
        }

        btnGuardar.setOnClickListener(v -> guardar());
    }

    private void cargarHorario() {
        Horario horario = dbHelper.obtenerHorario(horarioId);

        if (horario == null) {
            Toast.makeText(this, "No se encontró el horario", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvTituloPantalla.setText("Editar horario");
        btnGuardar.setText("Guardar cambios");

        etMedicamento.setText(horario.getMedicamento());
        activoOriginal = horario.isActivo();

        // Primero el momento (que sugiere una hora) y después la hora real guardada
        switch (horario.getMomento()) {
            case "Tarde": rbTarde.setChecked(true); break;
            case "Noche": rbNoche.setChecked(true); break;
            default:      rbManana.setChecked(true); break;
        }
        setHora(horario.getHora(), horario.getMinuto());

        actualizandoChecks = true;
        for (int i = 0; i < cbDias.length; i++) {
            cbDias[i].setChecked(horario.tomaElDia(i));
        }
        cbTodos.setChecked(todosLosDiasMarcados());
        actualizandoChecks = false;
    }

    private void guardar() {
        String medicamento = etMedicamento.getText().toString().trim();

        if (medicamento.isEmpty()) {
            etMedicamento.setError("Escribe el nombre del medicamento");
            return;
        }

        String dias = obtenerDias();
        if (dias.equals("0000000")) {
            Toast.makeText(this, "Selecciona al menos un día", Toast.LENGTH_SHORT).show();
            return;
        }

        Horario horario = new Horario(
                horarioId,
                sesion.getUsuarioId(),
                medicamento,
                obtenerMomento(),
                horaElegida,
                minutoElegido,
                dias,
                activoOriginal
        );

        if (horarioId == -1) {
            long nuevoId = dbHelper.insertarHorario(horario);
            if (nuevoId == -1) {
                Toast.makeText(this, "Error al guardar", Toast.LENGTH_SHORT).show();
                return;
            }
            horario.setId(nuevoId); // la alarma necesita el id real
            Toast.makeText(this, "Horario creado", Toast.LENGTH_SHORT).show();
        } else {
            dbHelper.actualizarHorario(horario);
            Toast.makeText(this, "Horario actualizado", Toast.LENGTH_SHORT).show();
        }

        // Programa (o reprograma) la alarma de este horario
        AlarmaHelper.programar(this, horario);

        finish();
    }

    // ===================== Auxiliares =====================

    private void setHora(int hora, int minuto) {
        horaElegida = hora;
        minutoElegido = minuto;
        tvHoraSeleccionada.setText(
                String.format(Locale.getDefault(), "%02d:%02d", hora, minuto));
    }

    private String obtenerMomento() {
        int id = rgMomento.getCheckedRadioButtonId();
        if (id == R.id.rbTarde) return "Tarde";
        if (id == R.id.rbNoche) return "Noche";
        return "Mañana";
    }

    // Devuelve algo como "1010100" (Lun, Mié, Vie)
    private String obtenerDias() {
        StringBuilder sb = new StringBuilder();
        for (CheckBox cb : cbDias) {
            sb.append(cb.isChecked() ? '1' : '0');
        }
        return sb.toString();
    }

    private boolean todosLosDiasMarcados() {
        for (CheckBox cb : cbDias) {
            if (!cb.isChecked()) return false;
        }
        return true;
    }
}