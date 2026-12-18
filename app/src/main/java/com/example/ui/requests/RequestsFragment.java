package com.example.ui.requests;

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
import com.example.databinding.FragmentRequestsBinding;
import com.example.model.BorrowRequest;
import com.example.model.User;

import java.util.List;

/**
 * Borrow Requests screen showing incoming and outgoing requests synced with the backend API.
 */
public class RequestsFragment extends Fragment {

    private FragmentRequestsBinding binding;
    private BorrowRequestAdapter adapter;
    private boolean showingIncoming = true;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRequestsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        User currentUser = apiRepo.getCurrentUser();
        String userId = currentUser != null ? currentUser.getId() : null;

        adapter = new BorrowRequestAdapter(userId, true, new BorrowRequestAdapter.ActionListener() {
            @Override
            public void onApprove(BorrowRequest request) {
                apiRepo.approveRequest(request.getId(), new ApiClient.ApiCallback<BorrowRequest>() {
                    @Override
                    public void onSuccess(BorrowRequest result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.msg_request_approved, Toast.LENGTH_SHORT).show();
                        loadRequests();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onReject(BorrowRequest request) {
                apiRepo.rejectRequest(request.getId(), new ApiClient.ApiCallback<BorrowRequest>() {
                    @Override
                    public void onSuccess(BorrowRequest result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.msg_request_rejected, Toast.LENGTH_SHORT).show();
                        loadRequests();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
            }

            @Override
            public void onMarkReturned(BorrowRequest request) {
                apiRepo.markReturned(request.getId(), new ApiClient.ApiCallback<BorrowRequest>() {
                    @Override
                    public void onSuccess(BorrowRequest result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.msg_item_returned, Toast.LENGTH_SHORT).show();
                        loadRequests();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                    }
                });
            }
        });

        binding.rvRequests.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRequests.setAdapter(adapter);

        binding.chipGroupRequestsTab.setOnCheckedStateChangeListener((group, checkedIds) -> {
            showingIncoming = checkedIds.isEmpty() || checkedIds.get(0) == R.id.chip_req_incoming;
            loadRequests();
        });

        loadRequests();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadRequests();
    }

    private void loadRequests() {
        if (binding == null) {
            return;
        }
        String type = showingIncoming ? "incoming" : "outgoing";
        BorrowBuddyApiRepository.getInstance(requireContext()).fetchRequests(
                type,
                new ApiClient.ApiCallback<List<BorrowRequest>>() {
                    @Override
                    public void onSuccess(List<BorrowRequest> list) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        adapter.submitList(list);
                        boolean empty = list.isEmpty();
                        binding.tvRequestsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvRequests.setVisibility(empty ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
