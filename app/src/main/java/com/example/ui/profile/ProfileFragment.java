package com.example.ui.profile;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentProfileBinding;
import com.example.model.BorrowRequest;
import com.example.model.Item;
import com.example.model.User;
import com.example.ui.common.ServerSettingsDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;

/**
 * Profile screen displaying online user details, activity counts, server settings, and logout.
 */
public class ProfileFragment extends Fragment {

    private FragmentProfileBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        bindProfile();

        binding.btnProfileEdit.setOnClickListener(v -> showEditProfileDialog());

        binding.btnProfileMyListings.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profileFragment_to_myListingsFragment));

        binding.btnProfileMyBorrowings.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profileFragment_to_myBorrowingsFragment));

        binding.btnProfileHistory.setOnClickListener(v ->
                Navigation.findNavController(v).navigate(R.id.action_profileFragment_to_historyFragment));

        binding.btnProfileServerSettings.setOnClickListener(v ->
                ServerSettingsDialog.show(requireContext()));

        binding.btnProfileLogout.setOnClickListener(v ->
                BorrowBuddyApiRepository.getInstance(requireContext()).logout(new ApiClient.ApiCallback<Boolean>() {
                    @Override
                    public void onSuccess(Boolean result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Navigation.findNavController(v).navigate(R.id.action_profileFragment_to_loginFragment);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        Navigation.findNavController(v).navigate(R.id.action_profileFragment_to_loginFragment);
                    }
                }));
    }

    @Override
    public void onResume() {
        super.onResume();
        bindProfile();
    }

    private void bindProfile() {
        if (binding == null) {
            return;
        }
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        User user = apiRepo.getCurrentUser();
        if (user != null) {
            binding.tvProfileName.setText(user.getFullName());
            binding.tvProfileEmail.setText(user.getEmail());
            binding.tvProfileMeta.setText(user.getPhone() + " • " + user.getDepartment());

            apiRepo.fetchItems(null, null, user.getId(), new ApiClient.ApiCallback<List<Item>>() {
                @Override
                public void onSuccess(List<Item> result) {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    binding.tvProfileListingsCount.setText(String.valueOf(result.size()));
                }

                @Override
                public void onError(String message) { }
            });
            apiRepo.fetchRequests("borrowings", new ApiClient.ApiCallback<List<BorrowRequest>>() {
                @Override
                public void onSuccess(List<BorrowRequest> result) {
                    if (!isAdded() || binding == null) {
                        return;
                    }
                    binding.tvProfileBorrowedCount.setText(String.valueOf(result.size()));
                }

                @Override
                public void onError(String message) { }
            });
        }
    }

    private void showEditProfileDialog() {
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(requireContext());
        User user = apiRepo.getCurrentUser();
        if (user == null) {
            return;
        }

        int padding = getResources().getDimensionPixelSize(R.dimen.spacing_md);
        LinearLayout container = new LinearLayout(requireContext());
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padding, padding, padding, 0);

        EditText etName = new EditText(requireContext());
        etName.setHint(R.string.hint_full_name);
        etName.setText(user.getFullName());
        container.addView(etName);

        EditText etPhone = new EditText(requireContext());
        etPhone.setHint(R.string.hint_phone);
        etPhone.setText(user.getPhone());
        container.addView(etPhone);

        EditText etDept = new EditText(requireContext());
        etDept.setHint(R.string.hint_department);
        etDept.setText(user.getDepartment());
        container.addView(etDept);

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.btn_edit_profile)
                .setView(container)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    String name = etName.getText().toString().trim();
                    String phone = etPhone.getText().toString().trim();
                    String dept = etDept.getText().toString().trim();
                    if (!TextUtils.isEmpty(name)) {
                        apiRepo.updateProfile(name, phone, dept, new ApiClient.ApiCallback<User>() {
                            @Override
                            public void onSuccess(User result) {
                                if (!isAdded() || binding == null) {
                                    return;
                                }
                                bindProfile();
                                Toast.makeText(requireContext(), R.string.msg_profile_updated, Toast.LENGTH_SHORT).show();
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
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
