package com.example.pastillerointeligente.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.models.Horario;

import java.util.List;
import java.util.Map;

public class HorarioAdapter extends RecyclerView.Adapter<HorarioAdapter.HorarioViewHolder> {

    // Tocar = editar · Mantener presionado = opciones (pausar / eliminar)
    public interface OnHorarioListener {
        void onEditar(Horario horario);
        void onOpciones(Horario horario);
    }

    private List<Horario> listaHorarios;
    private final OnHorarioListener listener;

    // firebaseId → true si el pastillero ya confirmó. null = sin pastillero vinculado
    private Map<String, Boolean> recibidos;

    public HorarioAdapter(List<Horario> listaHorarios, OnHorarioListener listener) {
        this.listaHorarios = listaHorarios;
        this.listener = listener;
    }

    @NonNull
    @Override
    public HorarioViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View vista = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_horario, parent, false);
        return new HorarioViewHolder(vista);
    }

    @Override
    public void onBindViewHolder(@NonNull HorarioViewHolder holder, int position) {
        Horario horario = listaHorarios.get(position);

        holder.tvHora.setText(horario.getHoraTexto());
        holder.tvMedicamento.setText(horario.getMedicamento());
        holder.tvDias.setText(horario.getTomaTexto() + " · " + horario.getDiasTexto());

        boolean activo = horario.isActivo();
        holder.itemView.setAlpha(activo ? 1f : 0.55f);
        pintarEstado(holder.tvEstado, horario);

        holder.itemView.setOnClickListener(v -> listener.onEditar(horario));
        holder.itemView.setOnLongClickListener(v -> {
            listener.onOpciones(horario);
            return true;
        });
    }

    // Pausado · ✓ Recibido · Pendiente (o nada si no hay pastillero)
    private void pintarEstado(TextView chip, Horario horario) {
        if (!horario.isActivo()) {
            mostrarChip(chip, "Pausado", false);
            return;
        }
        if (recibidos == null) {
            chip.setVisibility(View.GONE);
            return;
        }
        boolean recibido = horario.getFirebaseId() != null
                && Boolean.TRUE.equals(recibidos.get(horario.getFirebaseId()));
        mostrarChip(chip, recibido ? "✓ Recibido" : "Pendiente", recibido);
    }

    private void mostrarChip(TextView chip, String texto, boolean positivo) {
        chip.setVisibility(View.VISIBLE);
        chip.setText(texto);
        chip.setBackgroundResource(positivo ? R.drawable.bg_chip_turquesa : R.drawable.bg_chip_coral);
        chip.setTextColor(ContextCompat.getColor(chip.getContext(),
                positivo ? R.color.turquesa_oscuro : R.color.coral_oscuro));
    }

    @Override
    public int getItemCount() {
        return listaHorarios.size();
    }

    public void actualizarLista(List<Horario> nuevaLista) {
        this.listaHorarios = nuevaLista;
        notifyDataSetChanged();
    }

    public void setRecibidos(Map<String, Boolean> recibidos) {
        this.recibidos = recibidos;
        notifyDataSetChanged();
    }

    static class HorarioViewHolder extends RecyclerView.ViewHolder {
        TextView tvHora, tvMedicamento, tvDias, tvEstado;

        HorarioViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHora = itemView.findViewById(R.id.tvHora);
            tvMedicamento = itemView.findViewById(R.id.tvMedicamento);
            tvDias = itemView.findViewById(R.id.tvDias);
            tvEstado = itemView.findViewById(R.id.tvEstado);
        }
    }
}