package com.example.ui.item;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.data.remote.ImageLoader;
import com.example.databinding.FragmentItemDetailBinding;
import com.example.model.BorrowRequest;
import com.example.model.Item;
import com.example.model.User;

/**
 * Item Details screen loading item details and submitting borrow requests via the backend API.
 */
public class ItemDetailFragment extends Fragment {

    private FragmentItemDetailBinding binding;
    private Item currentItem;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentItemDetailBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        String itemId = getArguments() != null ? getArguments().getString("itemId") : null;
        if (itemId == null) {
            Navigation.findNavController(view).navigateUp();
            return;
        }

        binding.btnRequestBorrow.setEnabled(false);
        BorrowBuddyApiRepository.getInstance(requireContext()).fetchItemById(
                itemId,
                new ApiClient.ApiCallback<Item>() {
                    @Override
                    public void onSuccess(Item item) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        currentItem = item;
                        binding.btnRequestBorrow.setEnabled(true);
                        bindItemDetails();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                        Navigation.findNavController(view).navigateUp();
                    }
                }
        );

        binding.btnRequestBorrow.setOnClickListener(v -> submitBorrowRequest(v));
    }

    private void bindItemDetails() {
        ImageLoader.getInstance(requireContext()).load(
                binding.ivDetailPhoto,
                currentItem.getImagePath(),
                1000,
                R.drawable.ic_photo,
                com.google.android.material.R.attr.colorOnPrimaryContainer,
                56
        );
        binding.chipDetailCategory.setText(currentItem.getCategory());
        binding.tvDetailTitle.setText(currentItem.getTitle());
        binding.tvDetailOwner.setText(getString(R.string.label_owner_by, currentItem.getOwnerName()));
        binding.tvDetailDescription.setText(currentItem.getDescription());

        if (currentItem.isAvailable()) {
            binding.tvDetailStatus.setText(R.string.status_available);
            binding.tvDetailStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.bb_success));
        } else {
            binding.tvDetailStatus.setText(R.string.status_unavailable);
            binding.tvDetailStatus.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.bb_error));
        }

        User user = BorrowBuddyApiRepository.getInstance(requireContext()).getCurrentUser();
        boolean isOwnItem = user != null && currentItem.getOwnerId().equals(user.getId());

        if (isOwnItem) {
            binding.tilReturnDate.setVisibility(View.GONE);
            binding.btnRequestBorrow.setVisibility(View.GONE);
            binding.tvDetailNotice.setText(R.string.msg_own_item_notice);
            binding.tvDetailNotice.setVisibility(View.VISIBLE);
        } else if (!currentItem.isAvailable()) {
            binding.tilReturnDate.setVisibility(View.GONE);
            binding.btnRequestBorrow.setVisibility(View.GONE);
            binding.tvDetailNotice.setText(R.string.msg_item_unavailable_notice);
            binding.tvDetailNotice.setVisibility(View.VISIBLE);
        } else {
            binding.tilReturnDate.setVisibility(View.VISIBLE);
            binding.btnRequestBorrow.setVisibility(View.VISIBLE);
            binding.tvDetailNotice.setVisibility(View.GONE);
        }
    }

    private void submitBorrowRequest(View view) {
        if (currentItem == null) {
            return;
        }
        binding.tilReturnDate.setError(null);
        String returnDate = binding.etReturnDate.getText() != null
                ? binding.etReturnDate.getText().toString().trim() : "";

        if (TextUtils.isEmpty(returnDate)) {
            binding.tilReturnDate.setError(getString(R.string.error_return_date_required));
            return;
        }

        binding.btnRequestBorrow.setEnabled(false);
        BorrowBuddyApiRepository.getInstance(requireContext()).sendBorrowRequest(
                currentItem.getId(),
                returnDate,
                new ApiClient.ApiCallback<BorrowRequest>() {
                    @Override
                    public void onSuccess(BorrowRequest result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnRequestBorrow.setEnabled(true);
                        Toast.makeText(
                                requireContext(),
                                getString(R.string.msg_request_sent, currentItem.getOwnerName()),
                                Toast.LENGTH_SHORT
                        ).show();
                        Navigation.findNavController(view).navigateUp();
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnRequestBorrow.setEnabled(true);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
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
