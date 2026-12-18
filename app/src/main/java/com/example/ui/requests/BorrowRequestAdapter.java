package com.example.ui.requests;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.example.R;
import com.example.databinding.ItemBorrowRequestCardBinding;
import com.example.model.BorrowRequest;

import java.util.ArrayList;
import java.util.List;

/**
 * Reusable adapter for Borrow Requests, Active Borrowings, and Borrowing History.
 */
public class BorrowRequestAdapter extends RecyclerView.Adapter<BorrowRequestAdapter.ViewHolder> {

    public interface ActionListener {
        void onApprove(BorrowRequest request);
        void onReject(BorrowRequest request);
        void onMarkReturned(BorrowRequest request);
    }

    private final List<BorrowRequest> requests = new ArrayList<>();
    private final String currentUserId;
    private final boolean showActionButtons;
    private final ActionListener listener;

    public BorrowRequestAdapter(String currentUserId,
                                boolean showActionButtons,
                                ActionListener listener) {
        this.currentUserId = currentUserId;
        this.showActionButtons = showActionButtons;
        this.listener = listener;
    }

    public void submitList(List<BorrowRequest> newRequests) {
        requests.clear();
        if (newRequests != null) {
            requests.addAll(newRequests);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBorrowRequestCardBinding binding = ItemBorrowRequestCardBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(requests.get(position));
    }

    @Override
    public int getItemCount() {
        return requests.size();
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemBorrowRequestCardBinding binding;

        ViewHolder(ItemBorrowRequestCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(BorrowRequest req) {
            binding.tvReqItemTitle.setText(req.getItemTitle());
            binding.tvReqStatus.setText(req.getStatus());

            int statusColor = R.color.bb_on_surface_variant;
            if (BorrowRequest.STATUS_APPROVED.equals(req.getStatus())
                    || BorrowRequest.STATUS_RETURNED.equals(req.getStatus())) {
                statusColor = R.color.bb_success;
            } else if (BorrowRequest.STATUS_REJECTED.equals(req.getStatus())) {
                statusColor = R.color.bb_error;
            } else if (BorrowRequest.STATUS_PENDING.equals(req.getStatus())) {
                statusColor = R.color.bb_secondary;
            }
            binding.tvReqStatus.setTextColor(
                    ContextCompat.getColor(binding.getRoot().getContext(), statusColor));

            String parties = "Owner: " + req.getOwnerName() + " • Borrower: " + req.getBorrowerName();
            binding.tvReqParties.setText(parties);
            binding.tvReqDates.setText("Expected return: " + req.getExpectedReturnDate()
                    + " • Requested: " + req.getRequestedAtLabel());

            boolean isOwner = currentUserId != null && currentUserId.equals(req.getOwnerId());
            boolean isPendingOwner = showActionButtons
                    && isOwner
                    && BorrowRequest.STATUS_PENDING.equals(req.getStatus());
            boolean canReturn = showActionButtons
                    && BorrowRequest.STATUS_APPROVED.equals(req.getStatus());

            binding.layoutReqActions.setVisibility(isPendingOwner ? View.VISIBLE : View.GONE);
            binding.btnReqMarkReturned.setVisibility(canReturn ? View.VISIBLE : View.GONE);

            if (listener != null) {
                binding.btnReqApprove.setOnClickListener(v -> listener.onApprove(req));
                binding.btnReqReject.setOnClickListener(v -> listener.onReject(req));
                binding.btnReqMarkReturned.setOnClickListener(v -> listener.onMarkReturned(req));
            }
        }
    }
}
