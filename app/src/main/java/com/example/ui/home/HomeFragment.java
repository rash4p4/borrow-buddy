package com.example.ui.home;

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
import com.example.databinding.FragmentHomeBinding;
import com.example.model.Item;
import com.example.model.User;
import com.example.ui.common.ItemAdapter;

import java.util.ArrayList;
import java.util.List;

/**
 * Home screen showing greeting, quick actions, and recently added shared items from the backend.
 */
public class HomeFragment extends Fragment {

    private FragmentHomeBinding binding;
    private ItemAdapter recentAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        User user = BorrowBuddyApiRepository.getInstance(requireContext()).getCurrentUser();
        if (user != null) {
            binding.tvHomeGreeting.setText(getString(R.string.home_greeting_format, user.getFullName()));
        }

        recentAdapter = new ItemAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.getId());
            Navigation.findNavController(view).navigate(R.id.action_homeFragment_to_itemDetailFragment, args);
        });

        binding.rvRecentItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvRecentItems.setAdapter(recentAdapter);

        binding.fabAddItem.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_homeFragment_to_addItemFragment));

        binding.btnHomeMyListings.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_homeFragment_to_myListingsFragment));

        binding.btnHomeMyBorrowings.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_homeFragment_to_myBorrowingsFragment));

        binding.btnHomeHistory.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_homeFragment_to_historyFragment));

        binding.btnHomeBrowseAll.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.browseFragment));

        binding.btnSeeAllRecent.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.browseFragment));

        loadRecentItems();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadRecentItems();
    }

    private void loadRecentItems() {
        if (binding == null) {
            return;
        }
        BorrowBuddyApiRepository.getInstance(requireContext()).fetchItems(
                null,
                null,
                null,
                new ApiClient.ApiCallback<List<Item>>() {
                    @Override
                    public void onSuccess(List<Item> result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        List<Item> available = new ArrayList<>();
                        for (Item item : result) {
                            if (item.isAvailable()) {
                                available.add(item);
                            }
                            if (available.size() == 5) {
                                break;
                            }
                        }
                        recentAdapter.submitList(available);
                        boolean empty = available.isEmpty();
                        binding.cardHomeEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvRecentItems.setVisibility(empty ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.cardHomeEmpty.setVisibility(View.VISIBLE);
                        binding.rvRecentItems.setVisibility(View.GONE);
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
