package com.example.ui.browse;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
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
import com.example.databinding.FragmentBrowseBinding;
import com.example.model.Item;
import com.example.ui.common.ItemAdapter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Browse Items screen fetching shared items from the backend with keyword and category filtering.
 */
public class BrowseFragment extends Fragment {

    private FragmentBrowseBinding binding;
    private ItemAdapter itemAdapter;
    private String selectedCategory = "All";
    private String searchQuery = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentBrowseBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        itemAdapter = new ItemAdapter(item -> {
            Bundle args = new Bundle();
            args.putString("itemId", item.getId());
            Navigation.findNavController(view).navigate(R.id.action_browseFragment_to_itemDetailFragment, args);
        });

        binding.rvBrowseItems.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.rvBrowseItems.setAdapter(itemAdapter);

        binding.etSearchItems.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s != null ? s.toString().trim() : "";
                loadItems();
            }

            @Override
            public void afterTextChanged(Editable s) { }
        });

        binding.chipGroupCategories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) {
                selectedCategory = getString(R.string.filter_all);
            } else {
                int id = checkedIds.get(0);
                if (id == R.id.chip_cat_books) {
                    selectedCategory = getString(R.string.filter_books);
                } else if (id == R.id.chip_cat_calculators) {
                    selectedCategory = getString(R.string.filter_calculators);
                } else if (id == R.id.chip_cat_electronics) {
                    selectedCategory = getString(R.string.filter_electronics);
                } else if (id == R.id.chip_cat_tools) {
                    selectedCategory = getString(R.string.filter_tools);
                } else if (id == R.id.chip_cat_sports) {
                    selectedCategory = getString(R.string.filter_sports);
                } else {
                    selectedCategory = getString(R.string.filter_all);
                }
            }
            loadItems();
        });

        loadItems();
    }

    @Override
    public void onResume() {
        super.onResume();
        loadItems();
    }

    private void loadItems() {
        if (binding == null) {
            return;
        }
        String allLabel = getString(R.string.filter_all);
        String catParam = allLabel.equals(selectedCategory) ? null : selectedCategory;

        BorrowBuddyApiRepository.getInstance(requireContext()).fetchItems(
                catParam,
                searchQuery,
                null,
                new ApiClient.ApiCallback<List<Item>>() {
                    @Override
                    public void onSuccess(List<Item> result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        List<Item> filtered = filterLocallyIfNeeded(result, allLabel);
                        itemAdapter.submitList(filtered);
                        boolean empty = filtered.isEmpty();
                        binding.tvBrowseEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
                        binding.rvBrowseItems.setVisibility(empty ? View.GONE : View.VISIBLE);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.tvBrowseEmpty.setVisibility(View.VISIBLE);
                        binding.rvBrowseItems.setVisibility(View.GONE);
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
                    }
                }
        );
    }

    private List<Item> filterLocallyIfNeeded(List<Item> items, String allLabel) {
        List<Item> filtered = new ArrayList<>();
        String qLower = searchQuery.toLowerCase(Locale.US);
        for (Item item : items) {
            boolean matchesCat = allLabel.equals(selectedCategory)
                    || item.getCategory().equalsIgnoreCase(selectedCategory);
            boolean matchesQuery = qLower.isEmpty()
                    || item.getTitle().toLowerCase(Locale.US).contains(qLower)
                    || item.getDescription().toLowerCase(Locale.US).contains(qLower);
            if (matchesCat && matchesQuery) {
                filtered.add(item);
            }
        }
        return filtered;
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
