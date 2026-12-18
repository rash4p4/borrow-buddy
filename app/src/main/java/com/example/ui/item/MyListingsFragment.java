package com.example.ui.item;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentMyListingsBinding;
import com.example.model.Item;
import com.example.model.User;

import java.util.List;

/**
 * Displays items owned by the currently signed-in user from the backend API.
 */
public class MyListingsFragment extends Fragment {

    private FragmentMyListingsBinding binding;
    private MyListingsAdapter adapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentMyListingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        adapter = new MyListingsAdapter(new MyListingsAdapter.Listener() {
            @Override
            public void onEdit(Item item) {
                Bundle args = new Bundle();
                args.putString("itemId", item.getId());
                Navigation.findNavController(view).navigate(R.id.action_myListingsFragment_to_addItemFragment, args);
            }

            @Override
            public void onDelete(Item item) {
                apiRepo.deleteItem(item.getId(), new ApiClient.ApiCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Toast.makeText(requireContext(), R.string.msg_item_deleted, Toast.LENGTH_SHORT).show();
                        loadListings();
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

        binding.rvMyListings.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvMyListings.setAdapter(adapter);

        binding.fabMyListingsAdd.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_myListingsFragment_to_addItemFragment));

        loadListings();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadListings();
    }

    private void loadListings() {
        if (binding == null) {
            return;
        }
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        User user = apiRepo.getCurrentUser();
        if (user == null) {
            return;
        }
        apiRepo.fetchItems(null, null, user.getId(), new ApiClient.ApiCallback<List<Item>>() {
            @Override
            public void onSuccess(List<Item> listings) {
                if (!isAdded() || binding == null) {
                    return;
                }
                adapter.submitList(listings);
                boolean empty = listings.isEmpty();
                binding.tvMyListingsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                binding.rvMyListings.setVisibility(empty ? View.GONE : View.VISIBLE);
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
