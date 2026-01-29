package com.SIMATS.myapplication.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.SIMATS.myapplication.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Adapter for displaying mentees in RecyclerView
 */
public class MenteeAdapter extends RecyclerView.Adapter<MenteeAdapter.MenteeViewHolder> {

    private JSONArray mentees;
    private OnMenteeClickListener listener;

    public interface OnMenteeClickListener {
        void onMenteeClick(JSONObject mentee);
    }

    public MenteeAdapter(JSONArray mentees, OnMenteeClickListener listener) {
        this.mentees = mentees;
        this.listener = listener;
    }

    public void updateData(JSONArray newMentees) {
        this.mentees = newMentees;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MenteeViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mentee, parent, false);
        return new MenteeViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MenteeViewHolder holder, int position) {
        try {
            JSONObject mentee = mentees.getJSONObject(position);
            holder.bind(mentee);
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    @Override
    public int getItemCount() {
        return mentees != null ? mentees.length() : 0;
    }

    class MenteeViewHolder extends RecyclerView.ViewHolder {
        private TextView tvStudentName, tvStudentId;

        MenteeViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStudentName = itemView.findViewById(R.id.tvStudentName);
            tvStudentId = itemView.findViewById(R.id.tvStudentId);
        }

        void bind(JSONObject mentee) throws JSONException {
            String name = mentee.optString("name", "Unknown");
            String regNo = mentee.optString("reg_no", "");

            tvStudentName.setText(name);
            tvStudentId.setText("ID: " + regNo);

            // Click listener for the whole item
            itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onMenteeClick(mentee);
                }
            });
        }
    }
}
