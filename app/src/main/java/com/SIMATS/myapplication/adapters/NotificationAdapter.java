package com.SIMATS.myapplication.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.SIMATS.myapplication.R;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashSet;
import java.util.Set;

public class NotificationAdapter extends RecyclerView.Adapter<NotificationAdapter.ViewHolder> {

    private JSONArray notifications;
    private boolean selectionMode = false;
    private Set<Integer> selectedIds = new HashSet<>();
    private OnSelectionChangeListener selectionListener;
    private OnNotificationClickListener clickListener;

    public interface OnSelectionChangeListener {
        void onSelectionChanged(int count);
    }

    public interface OnNotificationClickListener {
        void onNotificationClick(int notificationId, boolean isRead);
    }

    public NotificationAdapter(JSONArray notifications) {
        this.notifications = notifications;
    }

    public void setSelectionListener(OnSelectionChangeListener listener) {
        this.selectionListener = listener;
    }

    public void setOnNotificationClickListener(OnNotificationClickListener listener) {
        this.clickListener = listener;
    }

    public void updateData(JSONArray notifications) {
        this.notifications = notifications;
        notifyDataSetChanged();
    }

    public void setSelectionMode(boolean enabled) {
        this.selectionMode = enabled;
        if (!enabled) {
            selectedIds.clear();
        }
        notifyDataSetChanged();
    }

    public boolean isSelectionMode() {
        return selectionMode;
    }

    public void clearSelection() {
        selectedIds.clear();
        notifyDataSetChanged();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(0);
        }
    }

    public Set<Integer> getSelectedIds() {
        return selectedIds;
    }

    public String getSelectedIdsAsString() {
        StringBuilder sb = new StringBuilder();
        for (Integer id : selectedIds) {
            if (sb.length() > 0) sb.append(",");
            sb.append(id);
        }
        return sb.toString();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_notification, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        try {
            JSONObject item = notifications.getJSONObject(position);
            int id = item.optInt("id", 0);
            boolean isRead = item.optInt("is_read", 0) == 1;
            
            holder.tvTitle.setText(item.optString("title", "Notification"));
            holder.tvMessage.setText(item.optString("message", ""));
            holder.tvDate.setText(item.optString("created_at", ""));
            
            // Color based on type (error=red, alert=blue)
            String type = item.optString("type", "info");
            if ("error".equals(type)) {
                holder.tvTitle.setTextColor(0xFFE53E3E); // Red
            } else {
                holder.tvTitle.setTextColor(0xFF2D3748); // Dark
            }
            
            // Highlight unread notifications
            if (!isRead) {
                holder.itemView.setBackgroundColor(0xFFE8F4FD); // Light blue background
                holder.tvTitle.setTextColor(0xFF1E88E5); // Blue title
            } else {
                holder.itemView.setBackgroundColor(0xFFFFFFFF); // White background
            }
            
            // Selection mode
            if (selectionMode) {
                holder.cbSelect.setVisibility(View.VISIBLE);
                holder.cbSelect.setChecked(selectedIds.contains(id));
                holder.cbSelect.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    if (isChecked) {
                        selectedIds.add(id);
                    } else {
                        selectedIds.remove(id);
                    }
                    if (selectionListener != null) {
                        selectionListener.onSelectionChanged(selectedIds.size());
                    }
                });
                holder.itemView.setOnClickListener(v -> {
                    holder.cbSelect.setChecked(!holder.cbSelect.isChecked());
                });
            } else {
                holder.cbSelect.setVisibility(View.GONE);
                holder.cbSelect.setOnCheckedChangeListener(null);
                holder.itemView.setOnClickListener(v -> {
                    if (clickListener != null) {
                        clickListener.onNotificationClick(id, isRead);
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public int getItemCount() {
        return notifications != null ? notifications.length() : 0;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle, tvMessage, tvDate;
        CheckBox cbSelect;

        ViewHolder(View itemView) {
            super(itemView);
            tvTitle = itemView.findViewById(R.id.tvTitle);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            tvDate = itemView.findViewById(R.id.tvDate);
            cbSelect = itemView.findViewById(R.id.cbSelect);
        }
    }
}
