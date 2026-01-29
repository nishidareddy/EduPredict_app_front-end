package com.SIMATS.myapplication.adapters;

import android.graphics.Color;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.SIMATS.myapplication.R;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Adapter for displaying counselling sessions in RecyclerView
 */
public class CounsellingAdapter extends RecyclerView.Adapter<CounsellingAdapter.SessionViewHolder> {

    private JSONArray sessions;
    private OnSessionActionListener listener;

    public interface OnSessionActionListener {
        void onApprove(JSONObject session);
        void onReject(JSONObject session);
        void onComplete(JSONObject session);
    }

    public CounsellingAdapter(JSONArray sessions, OnSessionActionListener listener) {
        this.sessions = sessions;
        this.listener = listener;
    }

    public void updateData(JSONArray newSessions) {
        this.sessions = newSessions;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public SessionViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_counselling_session, parent, false);
        return new SessionViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull SessionViewHolder holder, int position) {
        try {
            JSONObject session = sessions.getJSONObject(position);
            holder.bind(session);
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    @Override
    public int getItemCount() {
        return sessions != null ? sessions.length() : 0;
    }

    class SessionViewHolder extends RecyclerView.ViewHolder {
        private TextView tvStudentName, tvRiskReason, tvStatus;
        private LinearLayout coursesContainer;
        private Button btnApprove, btnReject, btnComplete;

        SessionViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStudentName = itemView.findViewById(R.id.tvStudentName);
            coursesContainer = itemView.findViewById(R.id.coursesContainer);
            tvRiskReason = itemView.findViewById(R.id.tvRiskReason);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            btnApprove = itemView.findViewById(R.id.btnApprove);
            btnReject = itemView.findViewById(R.id.btnReject);
            btnComplete = itemView.findViewById(R.id.btnComplete);
        }

        void bind(JSONObject session) throws JSONException {
            String studentName = session.optString("student_name", "Unknown");
            String status = session.optString("status", "requested");
            String requestReason = session.optString("request_reason", "");
            
            tvStudentName.setText(studentName);
            tvRiskReason.setText(requestReason);
            tvRiskReason.setVisibility(requestReason.isEmpty() ? View.GONE : View.VISIBLE);

            // Populate courses
            coursesContainer.removeAllViews();
            JSONArray courses = session.optJSONArray("courses");
            if (courses != null) {
                for (int i = 0; i < courses.length(); i++) {
                    JSONObject course = courses.getJSONObject(i);
                    addCourseView(course);
                }
            }

            // Reset visibility
            btnApprove.setVisibility(View.GONE);
            btnReject.setVisibility(View.GONE);
            btnComplete.setVisibility(View.GONE);
            tvStatus.setVisibility(View.GONE);

            // Show buttons/status based on status
            switch (status.toLowerCase()) {
                case "requested":
                    btnApprove.setVisibility(View.VISIBLE);
                    btnReject.setVisibility(View.VISIBLE);
                    break;
                case "pending":
                    btnComplete.setVisibility(View.VISIBLE);
                    tvStatus.setText("PENDING");
                    tvStatus.setBackgroundResource(R.drawable.bg_status_blue);
                    tvStatus.setVisibility(View.VISIBLE);
                    break;
                case "completed":
                    tvStatus.setText("COMPLETED");
                    tvStatus.setBackgroundResource(R.drawable.bg_chip_green);
                    tvStatus.setVisibility(View.VISIBLE);
                    break;
                case "rejected":
                    tvStatus.setText("REJECTED");
                    tvStatus.setBackgroundResource(R.drawable.bg_chip_red);
                    tvStatus.setVisibility(View.VISIBLE);
                    break;
            }

            // Button click listeners
            btnApprove.setOnClickListener(v -> {
                if (listener != null) listener.onApprove(session);
            });
            btnReject.setOnClickListener(v -> {
                if (listener != null) listener.onReject(session);
            });
            btnComplete.setOnClickListener(v -> {
                if (listener != null) listener.onComplete(session);
            });
        }

        private void addCourseView(JSONObject course) throws JSONException {
            // Programmatically creating a simple course row
            LinearLayout row = new LinearLayout(itemView.getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(0, 4, 0, 8);

            TextView tvTitle = new TextView(itemView.getContext());
            String code = course.optString("course_code", "");
            String name = course.optString("course_name", "Unknown Course");
            tvTitle.setText(code + " - " + name);
            tvTitle.setTextSize(13);
            tvTitle.setTextColor(Color.parseColor("#2D3748"));
            tvTitle.setTypeface(null, Typeface.BOLD);

            TextView tvDetails = new TextView(itemView.getContext());
            String slot = course.optString("slot", "N/A");
            String risk = course.optString("risk_level", "UNKNOWN");
            tvDetails.setText("Slot: " + slot + " | Risk: " + risk);
            tvDetails.setTextSize(11);
            tvDetails.setTextColor(Color.parseColor("#718096"));

            TextView tvReason = new TextView(itemView.getContext());
            String reason = course.optString("reason", "");
            if (!reason.isEmpty()) {
                tvReason.setText("Reason: " + reason);
                tvReason.setTextSize(10);
                tvReason.setTextColor(Color.parseColor("#4A5568"));
                tvReason.setPadding(0, 2, 0, 0);
            } else {
                tvReason.setVisibility(View.GONE);
            }

            // Academic Details
            TextView tvStats = new TextView(itemView.getContext());
            String att = course.optString("attendance", "N/A");
            String marks = course.optString("marks", "N/A");
            String attempts = course.optString("attempts", "0");
            int feePaid = course.optInt("fee_paid", -1);
            
            StringBuilder stats = new StringBuilder();
            stats.append("Att: ").append(att).append("% | Marks: ").append(marks).append("%");
            
            if (!attempts.equals("0") && !attempts.equals("N/A")) {
                stats.append(" | Attempts: ").append(attempts);
            }
            
            if (feePaid != -1) {
                stats.append(" | Fee: ").append(feePaid == 1 ? "Paid" : "Unpaid");
            }

            tvStats.setText(stats.toString());
            tvStats.setTextSize(10);
            tvStats.setTextColor(Color.parseColor("#718096"));
            tvStats.setPadding(0, 2, 0, 0);

            row.addView(tvTitle);
            row.addView(tvDetails);
            row.addView(tvReason);
            row.addView(tvStats);
            coursesContainer.addView(row);
        }
    }
}
