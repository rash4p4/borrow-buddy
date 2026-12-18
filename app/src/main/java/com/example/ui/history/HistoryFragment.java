package com.example.ui.history;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentHistoryBinding;
import com.example.model.BorrowRequest;
import com.example.model.User;
import com.example.ui.requests.BorrowRequestAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays borrowing and lending history from the backend API with All, Borrowed, Lent, Pending, and Returned filters.
 */
public class HistoryFragment extends Fragment {

    private FragmentHistoryBinding binding;
    private BorrowRequestAdapter adapter;
    private int selectedFilterId = R.id.chip_hist_all;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        User currentUser = BorrowBuddyApiRepository.getInstance(requireContext()).getCurrentUser();
        String userId = currentUser != null ? currentUser.getId() : null;

        adapter = new BorrowRequestAdapter(userId, false, null);
        binding.rvHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvHistory.setAdapter(adapter);

        binding.chipGroupHistory.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedFilterId = checkedIds.isEmpty() ? R.id.chip_hist_all : checkedIds.get(0);
            loadHistory();
        });

        loadHistory();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadHistory();
    }

    private void loadHistory() {
        if (binding == null) {
            return;
        }
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        User currentUser = apiRepo.getCurrentUser();
        String userId = currentUser != null ? currentUser.getId() : "";

        apiRepo.fetchRequests("history", new ApiClient.ApiCallback<List<BorrowRequest>>() {
            @Override
            public void onSuccess(List<BorrowRequest> all) {
                if (!isAdded() || binding == null) {
                    return;
                }
                List<BorrowRequest> filtered = new ArrayList<>();
                for (BorrowRequest req : all) {
                    if (selectedFilterId == R.id.chip_hist_borrowed) {
                        if (userId.equals(req.getBorrowerId())) {
                            filtered.add(req);
                        }
                    } else if (selectedFilterId == R.id.chip_hist_lent) {
                        if (userId.equals(req.getOwnerId())) {
                            filtered.add(req);
                        }
                    } else if (selectedFilterId == R.id.chip_hist_pending) {
                        if (BorrowRequest.STATUS_PENDING.equals(req.getStatus())) {
                            filtered.add(req);
                        }
                    } else if (selectedFilterId == R.id.chip_hist_returned) {
                        if (BorrowRequest.STATUS_RETURNED.equals(req.getStatus())) {
                            filtered.add(req);
                        }
                    } else {
                        filtered.add(req);
                    }
                }

                adapter.submitList(filtered);
                boolean empty = filtered.isEmpty();
                binding.tvHistoryEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.rvHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) {
                    return;
                }
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
