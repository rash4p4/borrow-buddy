package com.example.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.databinding.FragmentRegisterBinding;
import com.example.model.User;

/**
 * Registration screen creating a new Borrow Buddy user via the Tomcat REST API.
 */
public class RegisterFragment extends Fragment {

    private FragmentRegisterBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentRegisterBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        final int basePadding = getResources().getDimensionPixelSize(R.dimen.spacing_lg);
        ViewCompat.setOnApplyWindowInsetsListener(binding.registerRoot, (v, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(
                    basePadding + insets.left,
                    basePadding + insets.top,
                    basePadding + insets.right,
                    basePadding + insets.bottom
            );
            return windowInsets;
        });

        binding.btnRegister.setOnClickListener(v -> attemptRegister(v));
        binding.btnGoLogin.setOnClickListener(v ->
                Navigation.findNavController(v).navigateUp());
    }

    private void attemptRegister(View view) {
        binding.tilRegisterName.setError(null);
        binding.tilRegisterEmail.setError(null);
        binding.tilRegisterPhone.setError(null);
        binding.tilRegisterPassword.setError(null);
        binding.tilRegisterConfirm.setError(null);

        String name = textOf(binding.etRegisterName.getText());
        String email = textOf(binding.etRegisterEmail.getText());
        String phone = textOf(binding.etRegisterPhone.getText());
        String department = textOf(binding.etRegisterDepartment.getText());
        String password = binding.etRegisterPassword.getText() != null
                ? binding.etRegisterPassword.getText().toString() : "";
        String confirm = binding.etRegisterConfirm.getText() != null
                ? binding.etRegisterConfirm.getText().toString() : "";

        boolean valid = true;
        if (TextUtils.isEmpty(name)) {
            binding.tilRegisterName.setError(getString(R.string.error_name_required));
            valid = false;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilRegisterEmail.setError(getString(R.string.error_email_required));
            valid = false;
        }
        if (phone.length() < 7) {
            binding.tilRegisterPhone.setError(getString(R.string.error_phone_required));
            valid = false;
        }
        if (password.length() < 6) {
            binding.tilRegisterPassword.setError(getString(R.string.error_password_length));
            valid = false;
        }
        if (!password.equals(confirm)) {
            binding.tilRegisterConfirm.setError(getString(R.string.error_password_mismatch));
            valid = false;
        }
        if (!valid) {
            return;
        }

        binding.btnRegister.setEnabled(false);
        BorrowBuddyApiRepository.getInstance(requireContext()).register(
                name,
                email,
                phone,
                TextUtils.isEmpty(department) ? "Campus Member" : department,
                password,
                new ApiClient.ApiCallback<User>() {
                    @Override
                    public void onSuccess(User result) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnRegister.setEnabled(true);
                        Navigation.findNavController(view).navigate(R.id.action_registerFragment_to_homeFragment);
                    }

                    @Override
                    public void onError(String message) {
                        if (!isAdded() || binding == null) {
                            return;
                        }
                        binding.btnRegister.setEnabled(true);
                        binding.tilRegisterEmail.setError(message);
                    }
                }
        );
    }

    private String textOf(CharSequence text) {
        return text != null ? text.toString().trim() : "";
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
