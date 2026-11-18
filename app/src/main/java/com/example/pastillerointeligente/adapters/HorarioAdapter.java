package com.example.pastillerointeligente.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.SwitchCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.pastillerointeligente.R;
import com.example.pastillerointeligente.models.Horario;

import java.util.List;

public class HorarioAdapter extends RecyclerView.Adapter<HorarioAdapter.HorarioViewHolder> {

    // La Activity implementa esta interfaz para reaccionar a los clics
    public interface OnHorarioListener {
        void onEditar(Horario horario);
        void onEliminar(Horario horario);
        void onCambiarActivo(Horario horario, boolean activo);
    }

    private List<Horario> listaHorarios;
    private final OnHorarioListener listener;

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
        holder.tvMomento.setText(iconoMomento(horario.getMomento()));
        holder.tvMedicamento.setText(horario.getMedicamento());
        holder.tvDias.setText(horario.getDiasTexto());

        // Se quita el listener antes de marcar, para que no se dispare solo
        holder.swActivo.setOnCheckedChangeListener(null);
        holder.swActivo.setChecked(horario.isActivo());
        holder.swActivo.setOnCheckedChangeListener((boton, activo) ->
                listener.onCambiarActivo(horario, activo));

        // Los horarios pausados se ven más claros
        holder.itemView.setAlpha(horario.isActivo() ? 1f : 0.5f);

        holder.itemView.setOnClickListener(v -> listener.onEditar(horario));
        holder.btnEliminar.setOnClickListener(v -> listener.onEliminar(horario));
    }

    @Override
    public int getItemCount() {
        return listaHorarios.size();
    }

    public void actualizarLista(List<Horario> nuevaLista) {
        this.listaHorarios = nuevaLista;
        notifyDataSetChanged();
    }

    private String iconoMomento(String momento) {
        switch (momento) {
            case "Mañana": return "☀️ Mañana";
            case "Tarde":  return "🌤️ Tarde";
            case "Noche":  return "🌙 Noche";
            default:       return momento;
        }
    }

    static class HorarioViewHolder extends RecyclerView.ViewHolder {
        TextView tvHora, tvMomento, tvMedicamento, tvDias;
        SwitchCompat swActivo;
        ImageButton btnEliminar;

        HorarioViewHolder(@NonNull View itemView) {
            super(itemView);
            tvHora = itemView.findViewById(R.id.tvHora);
            tvMomento = itemView.findViewById(R.id.tvMomento);
            tvMedicamento = itemView.findViewById(R.id.tvMedicamento);
            tvDias = itemView.findViewById(R.id.tvDias);
            swActivo = itemView.findViewById(R.id.swActivo);
            btnEliminar = itemView.findViewById(R.id.btnEliminar);
        }
    }
}