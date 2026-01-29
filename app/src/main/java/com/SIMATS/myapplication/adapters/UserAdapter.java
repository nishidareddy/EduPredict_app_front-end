package com.SIMATS.myapplication.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.SIMATS.myapplication.R;
import com.SIMATS.myapplication.models.User;

import java.util.List;

/**
 * UserAdapter - RecyclerView adapter for displaying user list
 */
public class UserAdapter extends RecyclerView.Adapter<UserAdapter.UserViewHolder> {

    private List<User> users;
    private OnUserActionListener listener;
    private int currentUserId;

    public interface OnUserActionListener {
        void onToggleStatus(User user, int position);
        void onResetPassword(User user);
        void onDeleteUser(User user, int position);
    }

    public UserAdapter(List<User> users, int currentUserId, OnUserActionListener listener) {
        this.users = users;
        this.currentUserId = currentUserId;
        this.listener = listener;
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user, parent, false);
        return new UserViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        User user = users.get(position);
        holder.bind(user, position);
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    class UserViewHolder extends RecyclerView.ViewHolder {
        TextView tvStatus, tvUserName, tvUserInfo;
        Button btnToggleStatus, btnResetPassword, btnDelete;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvUserInfo = itemView.findViewById(R.id.tvUserInfo);
            btnToggleStatus = itemView.findViewById(R.id.btnToggleStatus);
            btnResetPassword = itemView.findViewById(R.id.btnResetPassword);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }

        void bind(User user, int position) {
            // Set user name
            tvUserName.setText(user.getName());

            // Set user info (reg_id • role)
            String roleDisplay = user.getRole().substring(0, 1).toUpperCase() + user.getRole().substring(1);
            tvUserInfo.setText(user.getRegId() + " • " + roleDisplay);

            // Set status badge
            if (user.isActive()) {
                tvStatus.setText("Active");
                tvStatus.setBackgroundResource(R.drawable.bg_status_active);
                btnToggleStatus.setText("Disable");
            } else {
                tvStatus.setText("Inactive");
                tvStatus.setBackgroundResource(R.drawable.bg_status_inactive);
                btnToggleStatus.setText("Enable");
            }

            // Hide actions if the user being shown is the same as the logged-in user
            if (user.getUserId() == currentUserId) {
                btnToggleStatus.setVisibility(View.GONE);
                btnResetPassword.setVisibility(View.GONE);
                btnDelete.setVisibility(View.GONE);
            } else {
                btnToggleStatus.setVisibility(View.VISIBLE);
                btnResetPassword.setVisibility(View.VISIBLE);
                btnDelete.setVisibility(View.VISIBLE);

                // Toggle status button click
                btnToggleStatus.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onToggleStatus(user, position);
                    }
                });

                // Reset password button click
                btnResetPassword.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onResetPassword(user);
                    }
                });

                // Delete button click
                btnDelete.setOnClickListener(v -> {
                    if (listener != null) {
                        listener.onDeleteUser(user, position);
                    }
                });
            }
        }
    }
}
