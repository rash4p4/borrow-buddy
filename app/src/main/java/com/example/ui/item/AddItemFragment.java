package com.example.ui.item;

import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.data.remote.ImageLoader;
import com.example.databinding.FragmentAddItemBinding;
import com.example.model.Item;

import java.util.Arrays;
import java.util.List;

/**
 * Add or Edit Item screen syncing shared items and photos with the Tomcat REST API.
 */
public class AddItemFragment extends Fragment {

    private FragmentAddItemBinding binding;
    private String editingItemId;
    private Uri selectedImageUri;
    private String existingImagePath;

    private final ActivityResultLauncher<PickVisualMediaRequest> pickPhotoLauncher =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) {
                    selectedImageUri = uri;
                    existingImagePath = null;
                    if (isAdded() && binding != null) {
                        updatePhotoPreview();
                    }
                }
            });

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentAddItemBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        List<String> fallbackCategories = Arrays.asList(
                getString(R.string.filter_books),
                getString(R.string.filter_calculators),
                getString(R.string.filter_electronics),
                getString(R.string.filter_tools),
                getString(R.string.filter_sports)
        );
        setCategories(fallbackCategories);

        apiRepo.fetchCategories(new ApiClient.ApiCallback<List<String>>() {
            @Override
            public void onSuccess(List<String> result) {
                if (!isAdded() || binding == null || result.isEmpty()) {
                    return;
                }
                setCategories(result);
            }

            @Override
            public void onError(String message) {
                // Keep fallback category list if offline/unreachable
            }
        });

        editingItemId = getArguments() != null ? getArguments().getString("itemId") : null;
        if (editingItemId != null) {
            binding.btnSaveItem.setText(R.string.btn_update_item);
            apiRepo.fetchItemById(editingItemId, new ApiClient.ApiCallback<Item>() {
                @Override
                public void onSuccess(Item existing) {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    binding.etItemTitle.setText(existing.getTitle());
                    binding.actvItemCategory.setText(existing.getCategory(), false);
                    binding.etItemDescription.setText(existing.getDescription());
                    binding.switchItemAvailable.setChecked(existing.isAvailable());
                    if (selectedImageUri == null) {
                        existingImagePath = existing.getImagePath();
                        updatePhotoPreview();
                    }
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

        updatePhotoPreview();

        binding.btnSelectPhoto.setOnClickListener(v ->
                pickPhotoLauncher.launch(new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        binding.btnRemovePhoto.setOnClickListener(v -> {
            selectedImageUri = null;
            existingImagePath = null;
            updatePhotoPreview();
        });

        binding.btnSaveItem.setOnClickListener(v -> saveItem(v));
    }

    private void updatePhotoPreview() {
        if (binding == null || !isAdded()) {
            return;
        }
        String previewSource = selectedImageUri != null
                ? selectedImageUri.toString()
                : existingImagePath;

        ImageLoader.getInstance(requireContext()).load(
                binding.ivItemPhotoPreview,
                previewSource,
                900,
                R.drawable.ic_photo,
                com.google.android.material.R.attr.colorPrimary,
                40
        );

        boolean hasPhoto = previewSource != null && !previewSource.trim().isEmpty();
        binding.tvPhotoStatus.setText(hasPhoto
                ? R.string.label_photo_selected
                : R.string.label_photo_placeholder);
        binding.btnRemovePhoto.setVisibility(hasPhoto ? View.VISIBLE : View.GONE);
    }

    private void setCategories(List<String> categories) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                requireContext(),
                android.R.layout.simple_dropdown_item_1line,
                categories
        );
        binding.actvItemCategory.setAdapter(adapter);
        if (editingItemId == null && !categories.isEmpty()) {
            binding.actvItemCategory.setText(categories.get(0), false);
        }
    }

    private void saveItem(View view) {
        binding.tilItemTitle.setError(null);
        binding.tilItemDescription.setError(null);

        String title = binding.etItemTitle.getText() != null
                ? binding.etItemTitle.getText().toString().trim() : "";
        String category = binding.actvItemCategory.getText() != null
                ? binding.actvItemCategory.getText().toString().trim() : getString(R.string.filter_books);
        String description = binding.etItemDescription.getText() != null
                ? binding.etItemDescription.getText().toString().trim() : "";
        boolean available = binding.switchItemAvailable.isChecked();

        boolean valid = true;
        if (TextUtils.isEmpty(title)) {
            binding.tilItemTitle.setError(getString(R.string.error_item_title_required));
            valid = false;
        }
        if (TextUtils.isEmpty(description)) {
            binding.tilItemDescription.setError(getString(R.string.error_item_desc_required));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setSavingEnabled(false);
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());

        if (selectedImageUri != null) {
            binding.tvPhotoStatus.setText(R.string.label_photo_uploading);
            apiRepo.uploadItemImage(selectedImageUri, new ApiClient.ApiCallback<String>() {
                @Override
                public void onSuccess(String uploadedPath) {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    existingImagePath = uploadedPath;
                    selectedImageUri = null;
                    submitItem(view, apiRepo, title, description, category, available, uploadedPath);
                }

                @Override
                public void onError(String message) {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    setSavingEnabled(true);
                    updatePhotoPreview();
                    Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
                }
            });
        } else {
            submitItem(view, apiRepo, title, description, category, available, existingImagePath);
        }
    }

    private void submitItem(View view,
                            BorrowBuddyApiRepository apiRepo,
                            String title,
                            String description,
                            String category,
                            boolean available,
                            String imagePath) {
        ApiClient.ApiCallback<Item> callback = new ApiClient.ApiCallback<Item>() {
            @Override
            public void onSuccess(Item result) {
                if (!isAdded() || binding == null) {
                    return;
                }
                setSavingEnabled(true);
                Toast.makeText(requireContext(), R.string.msg_item_saved, Toast.LENGTH_SHORT).show();
                Navigation.findNavController(view).navigateUp();
            }

            @Override
            public void onError(String message) {
                if (!isAdded() || binding == null) {
                    return;
                }
                setSavingEnabled(true);
                Toast.makeText(requireContext(), message, Toast.LENGTH_LONG).show();
            }
        };

        if (editingItemId != null) {
            apiRepo.updateItem(editingItemId, title, description, category, available, imagePath, callback);
        } else {
            apiRepo.createItem(title, description, category, available, imagePath, callback);
        }
    }

    private void setSavingEnabled(boolean enabled) {
        if (binding != null) {
            binding.btnSaveItem.setEnabled(enabled);
            binding.btnSelectPhoto.setEnabled(enabled);
            binding.btnRemovePhoto.setEnabled(enabled);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
