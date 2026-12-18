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
import com.example.databinding.FragmentMyBorrowingsBinding;
import com.example.model.BorrowRequest;
import com.example.model.User;

import java.util.List;

/**
 * Displays active items currently borrowed by the signed-in user from the backend API.
 */
public class MyBorrowingsFragment extends Fragment {

    private FragmentMyBorrowingsBinding binding;
    private BorrowRequestAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMyBorrowingsBinding.inflate(inflater, container, false);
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
            public void onApprove(BorrowRequest request) { }

            @Override
            public void onReject(BorrowRequest request) { }

            @Override
            public void onMarkReturned(BorrowRequest request) {
                apiRepo.markReturned(request.getId(), new ApiClient.ApiCallback<BorrowRequest>() {
                    @Override
                    public void onSuccess(BorrowRequest result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.msg_item_returned, Toast.LENGTH_SHORT).show();
                        loadBorrowings();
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

        binding.rvMyBorrowings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMyBorrowings.setAdapter(adapter);

        loadBorrowings();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadBorrowings();
    }

    private void loadBorrowings() {
        if (binding == null) {
            return;
        }
        BorrowBuddyApiRepository.getInstance(requireContext()).fetchRequests(
                "borrowings",
                new ApiClient.ApiCallback<List<BorrowRequest>>() {
                    @Override
                    public void onSuccess(List<BorrowRequest> active) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        adapter.submitList(active);
                        boolean empty = active.isEmpty();
                        binding.tvBorrowingsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvMyBorrowings.setVisibility(empty ? View.GONE : View.VISIBLE);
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
